package com.loanecommerce.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PageUtil {

    public static final int MAX_SIZE = 100;

    private PageUtil() {
    }

    /** Clamps page to >= 0 and size to 1..100. */
    public static PageRequest of(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE), sort);
    }
}
