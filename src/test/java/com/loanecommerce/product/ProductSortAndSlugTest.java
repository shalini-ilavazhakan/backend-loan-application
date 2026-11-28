package com.loanecommerce.product;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.loanecommerce.common.util.SlugUtil;

class ProductSortAndSlugTest {

    @Test
    void sortParsingIsLenient_andDefaultsToNewest() {
        assertEquals(ProductSort.PRICE_ASC, ProductSort.parse("price_asc"));
        assertEquals(ProductSort.PRICE_DESC, ProductSort.parse("PRICE-DESC"));
        assertEquals(ProductSort.NAME, ProductSort.parse(" name "));
        assertEquals(ProductSort.NEWEST, ProductSort.parse(null));
        assertEquals(ProductSort.NEWEST, ProductSort.parse("bogus"));
    }

    @Test
    void uniqueSlug_addsNumericSuffixOnCollision() {
        assertEquals("sofa-set", SlugUtil.unique("Sofa Set", s -> false));
        assertEquals("sofa-set-2", SlugUtil.unique("Sofa Set", Set.of("sofa-set")::contains));
        assertEquals("sofa-set-3", SlugUtil.unique("Sofa Set", Set.of("sofa-set", "sofa-set-2")::contains));
    }

    @Test
    void uniqueSlug_fallsBackWhenNameHasNoLettersOrDigits() {
        assertEquals("item", SlugUtil.unique("!!!", s -> false));
    }
}
