package com.loanecommerce.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.loanecommerce.dashboard.DashboardService.Row;
import com.loanecommerce.dashboard.dto.MonthlyOrders;
import com.loanecommerce.order.OrderStatus;

class DashboardAssembleTest {

    @Test
    void fillsGapMonthsWithZeros_oldestFirst_endingWithCurrentMonth() {
        List<MonthlyOrders> out = DashboardService.assemble(YearMonth.of(2026, 11), 4, List.of(
                new Row("2026-09", OrderStatus.PENDING, 2),
                new Row("2026-09", OrderStatus.APPROVED, 3),
                new Row("2026-11", OrderStatus.REJECTED, 1)));

        assertEquals(List.of(
                new MonthlyOrders("2026-08", 0, 0, 0, 0),
                new MonthlyOrders("2026-09", 5, 2, 3, 0),
                new MonthlyOrders("2026-10", 0, 0, 0, 0),
                new MonthlyOrders("2026-11", 1, 0, 0, 1)), out);
    }

    @Test
    void crossesYearBoundaryCorrectly() {
        List<MonthlyOrders> out = DashboardService.assemble(YearMonth.of(2027, 1), 3, List.of(
                new Row("2026-12", OrderStatus.APPROVED, 7)));

        assertEquals(List.of("2026-11", "2026-12", "2027-01"), out.stream().map(MonthlyOrders::month).toList());
        assertEquals(7, out.get(1).total());
    }

    @Test
    void ignoresRowsOutsideTheWindow() {
        List<MonthlyOrders> out = DashboardService.assemble(YearMonth.of(2026, 11), 2, List.of(
                new Row("2025-01", OrderStatus.APPROVED, 99)));

        assertEquals(0, out.stream().mapToLong(MonthlyOrders::total).sum());
    }
}
