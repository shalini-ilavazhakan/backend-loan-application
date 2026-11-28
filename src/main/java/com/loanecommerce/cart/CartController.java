package com.loanecommerce.cart;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.cart.dto.CartItemRequest;
import com.loanecommerce.cart.dto.CartView;
import com.loanecommerce.cart.dto.ReplaceCartRequest;
import com.loanecommerce.cart.dto.SetCustomerRequest;
import com.loanecommerce.common.security.SecurityUtils;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The caller's own cart only: the agent id always comes from the token, never from the request. */
@RestController
@RequestMapping("/api/cart")
@Tag(name = "Cart")
public class CartController {

    private final CartService carts;

    public CartController(CartService carts) {
        this.carts = carts;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public CartView get() {
        return carts.view(SecurityUtils.currentUserId());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public CartView replace(@Valid @RequestBody ReplaceCartRequest req) {
        return carts.replaceItems(SecurityUtils.currentUserId(), req.items(), req.customerId());
    }

    /** Adds to the existing quantity if the product is already in the cart. */
    @PostMapping("/items")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public CartView addItem(@Valid @RequestBody CartItemRequest req) {
        return carts.addItem(SecurityUtils.currentUserId(), req.productId(), req.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public CartView removeItem(@PathVariable String productId) {
        return carts.removeItem(SecurityUtils.currentUserId(), productId);
    }

    @PutMapping("/customer")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public CartView setCustomer(@Valid @RequestBody SetCustomerRequest req) {
        return carts.setCustomer(SecurityUtils.currentUserId(), req.customerId());
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public ResponseEntity<Void> clear() {
        carts.clear(SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }
}
