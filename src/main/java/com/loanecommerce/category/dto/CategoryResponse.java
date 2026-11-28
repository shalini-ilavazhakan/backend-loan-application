package com.loanecommerce.category.dto;

import com.loanecommerce.category.Category;

public record CategoryResponse(String id, String name, String slug, String parentId, boolean isActive) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.id(), c.name(), c.slug(), c.parentId(), c.isActive());
    }
}
