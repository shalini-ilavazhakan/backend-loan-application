package com.loanecommerce.dashboard.dto;

/** One calendar month (IST), formatted yyyy-MM. Months with no orders are included with zeros. */
public record MonthlyOrders(String month, long total, long pending, long approved, long rejected) {
}
