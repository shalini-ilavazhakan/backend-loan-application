package com.loanecommerce.user;

/** Permission codes. The enum name is the exact Spring authority string used in @PreAuthorize. */
public enum Permission {
    PRODUCT_VIEW,
    PRODUCT_MANAGE,
    CATEGORY_MANAGE,
    BRANCH_MANAGE,
    USER_MANAGE,
    CUSTOMER_VIEW,
    CUSTOMER_ADD,
    ORDER_CREATE,
    ORDER_VIEW_OWN,
    ORDER_VIEW_ALL,
    ORDER_APPROVE,
    DASHBOARD_VIEW
}
