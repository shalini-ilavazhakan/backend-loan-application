package com.loanecommerce.cart;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import com.loanecommerce.cart.dto.CartItemRequest;
import com.loanecommerce.cart.dto.CartView;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.customer.Customer;
import com.loanecommerce.customer.CustomerRepository;
import com.loanecommerce.customer.CustomerService;
import com.loanecommerce.customer.dto.CustomerResponse;
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.product.ProductStatus;

@Service
public class CartService {

    static final int MAX_QUANTITY = 100;
    static final int MAX_LINES = 50;

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final MongoTemplate mongo;
    private final ProductService products;
    private final CustomerService customers;
    private final CustomerRepository customerRepo;
    private final Clock clock;

    public CartService(MongoTemplate mongo, ProductService products, CustomerService customers,
            CustomerRepository customerRepo, Clock clock) {
        this.mongo = mongo;
        this.products = products;
        this.customers = customers;
        this.customerRepo = customerRepo;
        this.clock = clock;
    }

    // ---------- reads ----------

    public CartView view(String agentId) {
        Cart cart = find(agentId).orElse(empty(agentId));
        Map<String, Product> byId = products.findAllById(cart.items().stream().map(CartItem::productId).toList())
                .stream().collect(Collectors.toMap(Product::id, p -> p));

        BigDecimal total = BigDecimal.ZERO;
        List<CartView.Line> lines = new ArrayList<>();
        for (CartItem item : cart.items()) {
            Product p = byId.get(item.productId());
            boolean available = p != null && p.status() == ProductStatus.ACTIVE;
            if (p == null) {
                lines.add(new CartView.Line(item.productId(), null, "Removed product", null, BigDecimal.ZERO,
                        item.quantity(), BigDecimal.ZERO, false));
                continue;
            }
            BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(item.quantity()));
            if (available) {
                total = total.add(lineTotal);
            }
            lines.add(new CartView.Line(p.id(), p.sku(), p.name(),
                    p.images() == null || p.images().isEmpty() ? null : p.images().get(0),
                    p.price(), item.quantity(), lineTotal, available));
        }
        CustomerResponse customer = cart.customerRef() == null ? null
                : customerRepo.findByCustomerId(cart.customerRef()).map(CustomerResponse::from).orElse(null);
        return new CartView(customer, lines, total.setScale(2, java.math.RoundingMode.HALF_UP), cart.updatedAt());
    }

    public Optional<Cart> find(String agentId) {
        return Optional.ofNullable(mongo.findOne(Query.query(Criteria.where("agentId").is(agentId)), Cart.class));
    }

    // ---------- writes ----------

    /** Replaces every line. Duplicate products are merged by summing quantities. */
    public CartView replaceItems(String agentId, List<CartItemRequest> requested, String customerId) {
        List<CartItem> merged = merge(List.of(), requested);
        requireOrderable(merged);
        String customerRef = customerId == null || customerId.isBlank() ? null
                : customers.getByCustomerId(customerId).customerId();
        mutate(agentId, cart -> {
            Cart updated = cart.withItems(merged, clock.instant());
            return customerRef == null ? updated : updated.withCustomer(customerRef, clock.instant());
        });
        return view(agentId);
    }

    public CartView addItem(String agentId, String productId, int quantity) {
        mutate(agentId, cart -> {
            List<CartItem> merged = merge(cart.items(), List.of(new CartItemRequest(productId, quantity)));
            requireOrderable(merged.stream().filter(i -> i.productId().equals(productId)).toList());
            return cart.withItems(merged, clock.instant());
        });
        return view(agentId);
    }

    public CartView removeItem(String agentId, String productId) {
        mutate(agentId, cart -> {
            List<CartItem> remaining = cart.items().stream().filter(i -> !i.productId().equals(productId)).toList();
            if (remaining.size() == cart.items().size()) {
                throw new NotFoundException("Product is not in the cart");
            }
            return cart.withItems(remaining, clock.instant());
        });
        return view(agentId);
    }

    public CartView setCustomer(String agentId, String customerId) {
        Customer customer = customers.getByCustomerId(customerId);
        mutate(agentId, cart -> cart.withCustomer(customer.customerId(), clock.instant()));
        return view(agentId);
    }

    public void clear(String agentId) {
        mongo.remove(Query.query(Criteria.where("agentId").is(agentId)), Cart.class);
    }

    // ---------- used by the order module ----------

    /**
     * Atomically removes and returns the agent's cart. Because removal is a single database operation, two
     * simultaneous "place order" requests cannot both get the same cart (no duplicate orders).
     */
    public Optional<Cart> take(String agentId) {
        return Optional.ofNullable(
                mongo.findAndRemove(Query.query(Criteria.where("agentId").is(agentId)), Cart.class));
    }

    /** Puts a taken cart back after a failed order placement. A cart created meanwhile wins. */
    public void restore(Cart cart) {
        try {
            mongo.insert(cart);
        } catch (DuplicateKeyException e) {
            log.warn("Cart not restored for agent {}: a newer cart already exists", cart.agentId());
        }
    }

    // ---------- internals ----------

    private void mutate(String agentId, UnaryOperator<Cart> change) {
        for (int attempt = 0; ; attempt++) {
            Cart current = find(agentId).orElse(empty(agentId));
            Cart updated = change.apply(current);
            try {
                mongo.save(updated);
                return;
            } catch (DuplicateKeyException e) {
                // Two first-ever writes for the same agent raced; retry once against the winner's cart.
                if (attempt >= 1) {
                    throw e;
                }
            }
        }
    }

    private Cart empty(String agentId) {
        return new Cart(null, agentId, null, List.of(), null);
    }

    private static List<CartItem> merge(List<CartItem> existing, List<CartItemRequest> additions) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        existing.forEach(i -> quantities.merge(i.productId(), i.quantity(), Integer::sum));
        additions.forEach(a -> quantities.merge(a.productId(), a.quantity(), Integer::sum));
        if (quantities.size() > MAX_LINES) {
            throw new BadRequestException("CART_TOO_LARGE", "A cart can hold at most " + MAX_LINES + " different products");
        }
        List<CartItem> out = new ArrayList<>();
        quantities.forEach((id, qty) -> {
            if (qty > MAX_QUANTITY) {
                throw new BadRequestException("QUANTITY_TOO_HIGH", "Quantity per product cannot exceed " + MAX_QUANTITY);
            }
            out.add(new CartItem(id, qty));
        });
        return out;
    }

    /** Every product must exist and be ACTIVE. */
    private void requireOrderable(List<CartItem> items) {
        if (items.isEmpty()) {
            return;
        }
        Map<String, Product> byId = products.findAllById(items.stream().map(CartItem::productId).toList())
                .stream().collect(Collectors.toMap(Product::id, p -> p));
        for (CartItem item : items) {
            Product p = byId.get(item.productId());
            if (p == null) {
                throw new BadRequestException("PRODUCT_NOT_FOUND", "Product not found: " + item.productId());
            }
            if (p.status() != ProductStatus.ACTIVE) {
                throw new BadRequestException("PRODUCT_UNAVAILABLE", p.name() + " is not available");
            }
        }
    }
}
