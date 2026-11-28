package com.loanecommerce.dashboard.dto;

public record DashboardSummary(
        long totalOrders,
        long pendingOrders,
        long approvedOrders,
        long rejectedOrders,
        long activeProducts,
        long activeAgents) {
}
