package com.loanecommerce.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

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
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.product.ProductStatus;
import com.loanecommerce.user.UserService;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock OrderRepository repo;
    @Mock MongoTemplate mongo;
    @Mock CartService carts;
    @Mock CustomerService customers;
    @Mock ProductService products;
    @Mock UserService users;
    @Mock CounterService counters;
    @Mock AuditService audit;

    private final Instant now = Instant.parse("2026-11-28T06:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(repo, mongo, carts, customers, products, users, counters, audit, clock);
    }

    private static Product product(String id, ProductStatus status, String price) {
        return new Product(id, "SKU-" + id, "Product " + id, "slug-" + id, null, "c1", new BigDecimal(price),
                List.of(), Map.of(), status, "admin", Instant.EPOCH, Instant.EPOCH);
    }

    private static Cart cart(String customerRef, CartItem... items) {
        return new Cart("cart-1", "agent-1", customerRef, List.of(items), Instant.EPOCH);
    }

    private static Order order(String id, String agentId) {
        return new Order(id, "ORD-2026-000001", new CustomerSnapshot("CUST-000001", "Ravi", "+919876543210"),
                agentId, List.of(), BigDecimal.ZERO, null, OrderStatus.PENDING,
                List.of(new StatusChange(OrderStatus.PENDING, agentId, null, Instant.EPOCH)), null, null,
                Instant.EPOCH, 0L);
    }

    // ---------- place ----------

    @Test
    void place_snapshotsCustomerAndProducts_setsPending_andConsumesCart() {
        when(carts.take("agent-1")).thenReturn(Optional.of(cart("CUST-000001",
                new CartItem("p1", 2), new CartItem("p2", 1))));
        when(customers.getByCustomerId("CUST-000001")).thenReturn(
                new Customer("x", "CUST-000001", "Ravi Kumar", "+919876543210", "agent-1", Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(
                product("p1", ProductStatus.ACTIVE, "1000.50"), product("p2", ProductStatus.ACTIVE, "250.00")));
        when(counters.nextOrderNo()).thenReturn("ORD-2026-000045");
        when(repo.save(any(Order.class))).thenAnswer(i -> {
            Order o = i.getArgument(0);
            return new Order("o1", o.orderNo(), o.customer(), o.agentId(), o.items(), o.totalAmount(), o.notes(),
                    o.status(), o.statusHistory(), null, null, o.createdAt(), 0L);
        });

        Order placed = service.place("agent-1", "  urgent  ");

        assertEquals("ORD-2026-000045", placed.orderNo());
        assertEquals(OrderStatus.PENDING, placed.status());
        assertEquals("agent-1", placed.agentId());
        assertEquals("urgent", placed.notes());
        assertEquals(new CustomerSnapshot("CUST-000001", "Ravi Kumar", "+919876543210"), placed.customer());
        assertEquals(new OrderItem("p1", "SKU-p1", "Product p1", new BigDecimal("1000.50"), 2), placed.items().get(0));
        assertEquals(new BigDecimal("2251.00"), placed.totalAmount());
        verify(carts, never()).restore(any());
        verify(audit).log(eq("agent-1"), eq("ORDER_PLACED"), eq("order"), eq("o1"), any(Map.class));
    }

    @Test
    void place_withNoCart_is400_andNothingIsSaved() {
        when(carts.take("agent-1")).thenReturn(Optional.empty());

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.place("agent-1", null));

        assertEquals("EMPTY_CART", ex.getCode());
        verify(repo, never()).save(any());
    }

    @Test
    void place_withoutCustomer_is400_andCartIsRestored() {
        Cart c = cart(null, new CartItem("p1", 1));
        when(carts.take("agent-1")).thenReturn(Optional.of(c));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.place("agent-1", null));

        assertEquals("CUSTOMER_REQUIRED", ex.getCode());
        verify(carts).restore(c);
        verify(repo, never()).save(any());
    }

    @Test
    void place_withEmptyItems_is400_andCartIsRestored() {
        Cart c = cart("CUST-000001");
        when(carts.take("agent-1")).thenReturn(Optional.of(c));

        assertThrows(BadRequestException.class, () -> service.place("agent-1", null));

        verify(carts).restore(c);
    }

    @Test
    void place_withInactiveOrMissingProduct_is409_namesIt_andRestoresCart() {
        Cart c = cart("CUST-000001", new CartItem("p1", 1), new CartItem("p2", 1), new CartItem("gone", 1));
        when(carts.take("agent-1")).thenReturn(Optional.of(c));
        when(customers.getByCustomerId("CUST-000001")).thenReturn(
                new Customer("x", "CUST-000001", "Ravi", "+919876543210", "agent-1", Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(
                product("p1", ProductStatus.ACTIVE, "10.00"), product("p2", ProductStatus.INACTIVE, "10.00")));

        ConflictException ex = assertThrows(ConflictException.class, () -> service.place("agent-1", null));

        assertEquals("PRODUCT_UNAVAILABLE", ex.getCode());
        assertTrue(ex.getMessage().contains("Product p2"));
        assertTrue(ex.getMessage().contains("gone"));
        verify(carts).restore(c);
        verify(repo, never()).save(any());
    }

    @Test
    void place_whenSaveFails_restoresCart_andRethrows() {
        Cart c = cart("CUST-000001", new CartItem("p1", 1));
        when(carts.take("agent-1")).thenReturn(Optional.of(c));
        when(customers.getByCustomerId("CUST-000001")).thenReturn(
                new Customer("x", "CUST-000001", "Ravi", "+919876543210", "agent-1", Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.ACTIVE, "10.00")));
        when(counters.nextOrderNo()).thenReturn("ORD-2026-000001");
        when(repo.save(any(Order.class))).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, () -> service.place("agent-1", null));

        verify(carts).restore(c);
        verify(audit, never()).log(any(), any(), any(), any(), any());
    }

    // ---------- visibility ----------

    @Test
    void agent_canReadOwnOrder() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-1")));

        assertEquals("o1", service.get("o1", false, "agent-1").id());
    }

    @Test
    void agent_cannotReadAnotherAgentsOrder_reportedAsNotFound() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-2")));

        assertThrows(NotFoundException.class, () -> service.get("o1", false, "agent-1"));
    }

    @Test
    void viewAll_canReadAnyOrder() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-2")));

        assertEquals("o1", service.get("o1", true, "admin").id());
    }

    @Test
    void list_rejectsReversedDateRange() {
        assertThrows(BadRequestException.class, () -> service.list(true, "admin", null, null,
                java.time.LocalDate.of(2026, 11, 30), java.time.LocalDate.of(2026, 11, 1),
                org.springframework.data.domain.PageRequest.of(0, 20)));
    }

    // ---------- decisions ----------

    @Test
    void approve_savesApprovedOrder_andWritesAuditLog() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-1")));
        when(repo.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        Order approved = service.approve("o1", "admin-1");

        assertEquals(OrderStatus.APPROVED, approved.status());
        assertEquals("admin-1", approved.decidedBy());
        assertEquals(now, approved.decidedAt());
        assertEquals(2, approved.statusHistory().size());
        verify(audit).log(eq("admin-1"), eq("ORDER_APPROVED"), eq("order"), eq("o1"), any(Map.class));
    }

    @Test
    void reject_savesReason_andWritesAuditLog() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-1")));
        when(repo.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        Order rejected = service.reject("o1", " Income proof missing ", "admin-1");

        assertEquals(OrderStatus.REJECTED, rejected.status());
        assertEquals("Income proof missing", rejected.statusHistory().get(1).reason());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> meta =
                (ArgumentCaptor<Map<String, Object>>) (ArgumentCaptor<?>) ArgumentCaptor.forClass(Map.class);
        verify(audit).log(eq("admin-1"), eq("ORDER_REJECTED"), eq("order"), eq("o1"), meta.capture());
        assertEquals("Income proof missing", meta.getValue().get("reason"));
    }

    @Test
    void reject_withoutReason_isRejected_andNothingSaved() {
        when(repo.findById("o1")).thenReturn(Optional.of(order("o1", "agent-1")));

        assertThrows(BadRequestException.class, () -> service.reject("o1", "  ", "admin-1"));

        verify(repo, never()).save(any());
        verify(audit, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void decidingAnAlreadyDecidedOrder_is409_andNothingSaved() {
        Order approved = order("o1", "agent-1").approve("admin-1", now);
        when(repo.findById("o1")).thenReturn(Optional.of(approved));

        assertThrows(ConflictException.class, () -> service.approve("o1", "admin-2"));
        assertThrows(ConflictException.class, () -> service.reject("o1", "late", "admin-2"));

        verify(repo, never()).save(any());
        verify(audit, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void decidingUnknownOrder_is404() {
        when(repo.findById("nope")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.approve("nope", "admin-1"));
    }
}
