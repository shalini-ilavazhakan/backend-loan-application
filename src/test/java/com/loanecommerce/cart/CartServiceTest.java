package com.loanecommerce.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import com.loanecommerce.cart.dto.CartItemRequest;
import com.loanecommerce.cart.dto.CartView;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.customer.CustomerRepository;
import com.loanecommerce.customer.CustomerService;
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.product.ProductStatus;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock MongoTemplate mongo;
    @Mock ProductService products;
    @Mock CustomerService customers;
    @Mock CustomerRepository customerRepo;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneOffset.UTC);
    private CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(mongo, products, customers, customerRepo, clock);
    }

    private static Product product(String id, ProductStatus status, String price) {
        return new Product(id, "SKU-" + id, "Product " + id, "slug-" + id, null, "c1", new BigDecimal(price),
                List.of("img-" + id), Map.of(), status, "admin", Instant.EPOCH, Instant.EPOCH);
    }

    private void existingCart(Cart cart) {
        when(mongo.findOne(any(Query.class), eq(Cart.class))).thenReturn(cart);
    }

    private Cart savedCart() {
        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);
        verify(mongo).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void addItem_toEmptyCart_createsItForTheAgent() {
        existingCart(null);
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.ACTIVE, "100.00")));

        service.addItem("agent-1", "p1", 2);

        Cart saved = savedCart();
        assertEquals("agent-1", saved.agentId());
        assertEquals(List.of(new CartItem("p1", 2)), saved.items());
    }

    @Test
    void addItem_alreadyInCart_addsQuantity() {
        existingCart(new Cart("c1", "agent-1", null, List.of(new CartItem("p1", 2)), Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.ACTIVE, "100.00")));

        service.addItem("agent-1", "p1", 3);

        assertEquals(List.of(new CartItem("p1", 5)), savedCart().items());
    }

    @Test
    void addItem_pushingQuantityOverLimit_is400() {
        existingCart(new Cart("c1", "agent-1", null, List.of(new CartItem("p1", 99)), Instant.EPOCH));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.addItem("agent-1", "p1", 2));

        assertEquals("QUANTITY_TOO_HIGH", ex.getCode());
        verify(mongo, never()).save(any(Cart.class));
    }

    @Test
    void addItem_inactiveProduct_is400() {
        existingCart(null);
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.DRAFT, "100.00")));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.addItem("agent-1", "p1", 1));

        assertEquals("PRODUCT_UNAVAILABLE", ex.getCode());
        verify(mongo, never()).save(any(Cart.class));
    }

    @Test
    void addItem_unknownProduct_is400() {
        existingCart(null);
        when(products.findAllById(any())).thenReturn(List.of());

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.addItem("agent-1", "nope", 1));

        assertEquals("PRODUCT_NOT_FOUND", ex.getCode());
    }

    @Test
    void replaceItems_mergesDuplicateLines() {
        existingCart(null);
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.ACTIVE, "10.00")));

        service.replaceItems("agent-1", List.of(new CartItemRequest("p1", 1), new CartItemRequest("p1", 4)), null);

        assertEquals(List.of(new CartItem("p1", 5)), savedCart().items());
    }

    @Test
    void replaceItems_tooManyLines_is400() {
        List<CartItemRequest> lines = new java.util.ArrayList<>();
        for (int i = 0; i < 51; i++) {
            lines.add(new CartItemRequest("p" + i, 1));
        }

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.replaceItems("agent-1", lines, null));

        assertEquals("CART_TOO_LARGE", ex.getCode());
    }

    @Test
    void removeItem_notInCart_is404() {
        existingCart(new Cart("c1", "agent-1", null, List.of(new CartItem("p1", 1)), Instant.EPOCH));

        assertThrows(NotFoundException.class, () -> service.removeItem("agent-1", "other"));
        verify(mongo, never()).save(any(Cart.class));
    }

    @Test
    void removeItem_removesOnlyThatLine() {
        existingCart(new Cart("c1", "agent-1", null,
                List.of(new CartItem("p1", 1), new CartItem("p2", 2)), Instant.EPOCH));

        service.removeItem("agent-1", "p1");

        assertEquals(List.of(new CartItem("p2", 2)), savedCart().items());
    }

    @Test
    void setCustomer_storesTheCustomersBusinessId() {
        existingCart(new Cart("c1", "agent-1", null, List.of(), Instant.EPOCH));
        when(customers.getByCustomerId("cust-000001")).thenReturn(
                new com.loanecommerce.customer.Customer("x", "CUST-000001", "Ravi", "+919876543210", "a", Instant.EPOCH));

        service.setCustomer("agent-1", "cust-000001");

        assertEquals("CUST-000001", savedCart().customerRef());
    }

    @Test
    void firstWriteRace_retriesOnceAgainstTheWinnersCart() {
        when(mongo.findOne(any(Query.class), eq(Cart.class))).thenReturn(null,
                new Cart("c1", "agent-1", null, List.of(new CartItem("p9", 1)), Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(product("p1", ProductStatus.ACTIVE, "10.00")));
        when(mongo.save(any(Cart.class))).thenThrow(new DuplicateKeyException("dup")).thenAnswer(i -> i.getArgument(0));

        service.addItem("agent-1", "p1", 1);

        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);
        verify(mongo, org.mockito.Mockito.times(2)).save(captor.capture());
        assertEquals(List.of(new CartItem("p9", 1), new CartItem("p1", 1)), captor.getAllValues().get(1).items());
    }

    @Test
    void view_totalsOnlyAvailableItems_andFlagsUnavailableOnes() {
        existingCart(new Cart("c1", "agent-1", null, List.of(
                new CartItem("p1", 2), new CartItem("p2", 1), new CartItem("gone", 1)), Instant.EPOCH));
        when(products.findAllById(any())).thenReturn(List.of(
                product("p1", ProductStatus.ACTIVE, "100.50"), product("p2", ProductStatus.INACTIVE, "999.00")));

        CartView view = service.view("agent-1");

        assertEquals(new BigDecimal("201.00"), view.totalAmount());
        assertEquals(true, view.items().get(0).available());
        assertEquals(false, view.items().get(1).available());
        assertEquals(false, view.items().get(2).available());
    }
}
