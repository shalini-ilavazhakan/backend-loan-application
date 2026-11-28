package com.loanecommerce.common.util;

import java.text.Normalizer;
import java.util.Locale;

public final class SlugUtil {

    private SlugUtil() {
    }

    /** Slug from {@code name}; appends -2, -3, ... until {@code exists} says it is free. */
    public static String unique(String name, java.util.function.Predicate<String> exists) {
        String base = slugify(name);
        if (base.isEmpty()) {
            base = "item";
        }
        String candidate = base;
        int i = 2;
        while (exists.test(candidate)) {
            candidate = base + "-" + i++;
        }
        return candidate;
    }

    public static String slugify(String input) {
        if (input == null) {
            return "";
        }
        String s = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        return s;
    }
}
