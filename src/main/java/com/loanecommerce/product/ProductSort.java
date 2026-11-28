package com.loanecommerce.product;

import org.springframework.data.domain.Sort;

public enum ProductSort {
    NEWEST(Sort.by(Sort.Direction.DESC, "createdAt")),
    PRICE_ASC(Sort.by(Sort.Direction.ASC, "price").and(Sort.by("id"))),
    PRICE_DESC(Sort.by(Sort.Direction.DESC, "price").and(Sort.by("id"))),
    NAME(Sort.by(Sort.Direction.ASC, "name").and(Sort.by("id")));

    private final Sort sort;

    ProductSort(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }

    /** Lenient parser for query parameters ("price_asc", "PRICE-ASC"); unknown or missing -> NEWEST. */
    public static ProductSort parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return NEWEST;
        }
        try {
            return valueOf(raw.trim().toUpperCase().replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return NEWEST;
        }
    }
}
