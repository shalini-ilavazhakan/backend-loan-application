package com.loanecommerce.publicapi.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.loanecommerce.product.Product;

/** Customer-facing product. No status, audit fields or internal ids beyond the product id. */
public record PublicProductResponse(
        String id, String sku, String name, String slug, String description, String categoryId,
        String categorySlug, BigDecimal price, List<String> images, Map<String, String> specs) {

    public static PublicProductResponse from(Product p, String categorySlug) {
        return new PublicProductResponse(p.id(), p.sku(), p.name(), p.slug(), p.description(), p.categoryId(),
                categorySlug, p.price(), p.images(), p.specs());
    }
}
