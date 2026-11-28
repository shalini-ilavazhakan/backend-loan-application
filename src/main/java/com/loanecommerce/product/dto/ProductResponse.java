package com.loanecommerce.product.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductStatus;

/** Admin view (includes status and audit fields). */
public record ProductResponse(
        String id, String sku, String name, String slug, String description, String categoryId,
        BigDecimal price, List<String> images, Map<String, String> specs, ProductStatus status,
        String createdBy, Instant createdAt, Instant updatedAt) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.id(), p.sku(), p.name(), p.slug(), p.description(), p.categoryId(), p.price(),
                p.images(), p.specs(), p.status(), p.createdBy(), p.createdAt(), p.updatedAt());
    }
}
