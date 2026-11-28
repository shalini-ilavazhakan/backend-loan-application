package com.loanecommerce.category;

/** Lets the category module ask the product module whether a category is in use, without a package cycle. */
public interface CategoryUsage {

    boolean isCategoryUsed(String categoryId);
}
