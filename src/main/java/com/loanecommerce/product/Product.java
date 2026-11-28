package com.loanecommerce.product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Price is for display only (stored as Decimal128). There are no payments in this system. */
@Document("products")
public record Product(
        @Id String id,
        String sku,
        String name,
        String slug,
        String description,
        String categoryId,
        BigDecimal price,
        List<String> images,
        Map<String, String> specs,
        ProductStatus status,
        String createdBy,
        Instant createdAt,
        Instant updatedAt) {
}
