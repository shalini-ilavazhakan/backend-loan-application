package com.loanecommerce.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SlugUtilTest {

    @Test
    void slugifiesNames() {
        assertEquals("samsung-galaxy-s24-ultra", SlugUtil.slugify("  Samsung Galaxy S24 Ultra! "));
        assertEquals("cafe-table", SlugUtil.slugify("Café Table"));
        assertEquals("", SlugUtil.slugify(null));
    }
}
