package com.loanecommerce.publicapi.dto;

import com.loanecommerce.category.Category;

public record PublicCategoryResponse(String id, String name, String slug, String parentId) {

    public static PublicCategoryResponse from(Category c) {
        return new PublicCategoryResponse(c.id(), c.name(), c.slug(), c.parentId());
    }
}
