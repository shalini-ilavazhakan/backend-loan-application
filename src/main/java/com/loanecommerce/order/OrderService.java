package com.loanecommerce.order;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.cart.Cart;
import com.loanecommerce.cart.CartItem;
import com.loanecommerce.cart.CartService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.sequence.CounterService;
import com.loanecommerce.customer.Customer;
import com.loanecommerce.customer.CustomerService;
import com.loanecommerce.order.dto.OrderResponse;
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.product.ProductStatus;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repo;
    private final MongoTemplate mongo;
    private final CartService carts;
    private final CustomerService customers;
    private final ProductService products;
    private final UserService users;
    private final CounterService counters;
    private final AuditService audit;
    private final Clock clock;

    public OrderService(OrderRepository repo, MongoTemplate mongo, CartService carts, CustomerService customers,
            ProductService products, UserService users, CounterService counters, AuditService audit, Clock clock) {
        this.repo = repo;
        this.mongo = mongo;
        this.carts = carts;
        this.customers = customers;
        this.products = products;
        this.users = users;
        this.counters = counters;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Places an order from the agent's cart: snapshots the customer and the products (name, SKU, price), sets
     * status PENDING and clears the cart. The cart is taken atomically first, so a double click or two devices
     * cannot create two orders; if anything fails the cart is put back untouched.
     */
    public Order place(String agentId, String notes) {
        Cart cart = carts.take(agentId)
                .orElseThrow(() -> new BadRequestException("EMPTY_CART", "Your cart is empty"));
        Order saved;
        try {
            saved = buildAndSave(agentId, cart, notes);
        } catch (RuntimeException e) {
            carts.restore(cart);
            throw e;
        }
        audit.log(agentId, "ORDER_PLACED", "order", saved.id(), Map.of(
                "orderNo", saved.orderNo(),
                "customerId", saved.customer().customerId(),
                "lines", saved.items().size()));
        log.info("Order placed orderNo={} agentId={}", saved.orderNo(), agentId);
        return saved;
    }

    private Order buildAndSave(String agentId, Cart cart, String notes) {
        if (cart.items() == null || cart.items().isEmpty()) {
            throw new BadRequestException("EMPTY_CART", "Your cart is empty");
        }
        if (cart.customerRef() == null) {
            throw new BadRequestException("CUSTOMER_REQUIRED", "Select a customer before placing the order");
        }
        Customer customer = customers.getByCustomerId(cart.customerRef());

        Map<String, Product> byId = products.findAllById(cart.items().stream().map(CartItem::productId).toList())
                .stream().collect(Collectors.toMap(Product::id, p -> p));

        List<OrderItem> items = new ArrayList<>();
        List<String> unavailable = new ArrayList<>();
        for (CartItem line : cart.items()) {
            Product p = byId.get(line.productId());
            if (p == null || p.status() != ProductStatus.ACTIVE) {
                unavailable.add(p == null ? line.productId() : p.name());
                continue;
            }
            items.add(new OrderItem(p.id(), p.sku(), p.name(), p.price(), line.quantity()));
        }
        if (!unavailable.isEmpty()) {
            throw new ConflictException("PRODUCT_UNAVAILABLE",
                    "These products are no longer available: " + String.join(", ", unavailable)
                            + ". Remove them from the cart and try again.");
        }

        Order order = Order.place(counters.nextOrderNo(),
                new CustomerSnapshot(customer.customerId(), customer.name(), customer.mobile()),
                agentId, items, blankToNull(notes), clock.instant());
        return repo.save(order);
    }

    public Page<Order> list(boolean viewAll, String currentUserId, String agentFilter, OrderStatus status,
            LocalDate from, LocalDate to, Pageable pageable) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new BadRequestException("INVALID_DATE_RANGE", "'to' must not be before 'from'");
        }
        var query = OrderQueryBuilder.build(viewAll, currentUserId, agentFilter, status, from, to);
        long total = mongo.count(org.springframework.data.mongodb.core.query.Query.of(query).limit(-1).skip(-1),
                Order.class);
        List<Order> content = mongo.find(
                org.springframework.data.mongodb.core.query.Query.of(query).with(pageable), Order.class);
        return PageableExecutionUtils.getPage(content, pageable, () -> total);
    }

    /**
     * Agents may only see their own orders. Someone else's order is reported as 404, not 403, so order ids
     * cannot be probed.
     */
    public Order get(String id, boolean viewAll, String currentUserId) {
        Order order = repo.findById(id).orElseThrow(() -> new NotFoundException("Order not found"));
        if (!viewAll && !currentUserId.equals(order.agentId())) {
            throw new NotFoundException("Order not found");
        }
        return order;
    }

    public Order approve(String id, String actorId) {
        Order decided = repo.findById(id).orElseThrow(() -> new NotFoundException("Order not found"))
                .approve(actorId, clock.instant());
        return saveDecision(decided, "ORDER_APPROVED", actorId, Map.of("orderNo", decided.orderNo()));
    }

    public Order reject(String id, String reason, String actorId) {
        Order decided = repo.findById(id).orElseThrow(() -> new NotFoundException("Order not found"))
                .reject(actorId, reason, clock.instant());
        return saveDecision(decided, "ORDER_REJECTED", actorId,
                Map.of("orderNo", decided.orderNo(), "reason", reason.trim()));
    }

    /** Saving with the loaded @Version means a concurrent decision fails with HTTP 409 instead of overwriting. */
    private Order saveDecision(Order decided, String action, String actorId, Map<String, Object> meta) {
        Order saved = repo.save(decided);
        audit.log(actorId, action, "order", saved.id(), meta);
        log.info("{} orderNo={} by={}", action, saved.orderNo(), actorId);
        return saved;
    }

    // ---------- response mapping ----------

    public OrderResponse toResponse(Order order) {
        return toResponses(List.of(order)).get(0);
    }

    public List<OrderResponse> toResponses(List<Order> orders) {
        Set<String> agentIds = orders.stream().map(Order::agentId).collect(Collectors.toSet());
        Map<String, String> names = new HashMap<>();
        for (User u : users.findAllById(agentIds)) {
            names.put(u.getId(), u.getName());
        }
        return orders.stream().map(o -> OrderResponse.from(o, names.get(o.agentId()))).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
