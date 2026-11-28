package com.loanecommerce.order;

import java.time.LocalDate;

import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.common.util.PageUtil;
import com.loanecommerce.order.dto.OrderResponse;
import com.loanecommerce.order.dto.PlaceOrderRequest;
import com.loanecommerce.order.dto.RejectOrderRequest;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders")
public class OrderController {

    private static final String VIEW_ANY = "hasAnyAuthority('ORDER_VIEW_OWN','ORDER_VIEW_ALL')";

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    /** Places an order from the caller's cart. The body is optional. */
    @PostMapping
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public ResponseEntity<OrderResponse> place(@Valid @RequestBody(required = false) PlaceOrderRequest req) {
        Order order = orders.place(SecurityUtils.currentUserId(), req == null ? null : req.notes());
        return ResponseEntity.status(HttpStatus.CREATED).body(orders.toResponse(order));
    }

    /**
     * ORDER_VIEW_ALL: every order (optional agentId filter). Otherwise only the caller's own orders.
     * from/to are ISO dates (yyyy-MM-dd), inclusive, interpreted in IST.
     */
    @GetMapping
    @PreAuthorize(VIEW_ANY)
    public PageResponse<OrderResponse> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String agentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageUtil.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        var result = orders.list(SecurityUtils.hasAuthority("ORDER_VIEW_ALL"), SecurityUtils.currentUserId(),
                agentId, status, from, to, pageable);
        var responses = orders.toResponses(result.getContent());
        return new PageResponse<>(responses, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages());
    }

    @GetMapping("/{id}")
    @PreAuthorize(VIEW_ANY)
    public OrderResponse get(@PathVariable String id) {
        return orders.toResponse(
                orders.get(id, SecurityUtils.hasAuthority("ORDER_VIEW_ALL"), SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('ORDER_APPROVE')")
    public OrderResponse approve(@PathVariable String id) {
        return orders.toResponse(orders.approve(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('ORDER_APPROVE')")
    public OrderResponse reject(@PathVariable String id, @Valid @RequestBody RejectOrderRequest req) {
        return orders.toResponse(orders.reject(id, req.reason(), SecurityUtils.currentUserId()));
    }
}
