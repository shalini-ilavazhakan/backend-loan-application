package com.loanecommerce.dashboard;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.dashboard.dto.DashboardSummary;
import com.loanecommerce.dashboard.dto.MonthlyOrders;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    public DashboardSummary summary() {
        return dashboard.summary();
    }

    /** months = how many calendar months to return, ending with the current one (default 12, max 36). */
    @GetMapping("/orders-by-month")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    public List<MonthlyOrders> ordersByMonth(@RequestParam(defaultValue = "12") int months) {
        return dashboard.ordersByMonth(months);
    }
}
