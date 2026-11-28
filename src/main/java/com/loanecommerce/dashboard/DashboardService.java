package com.loanecommerce.dashboard;

import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.DateOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import com.loanecommerce.dashboard.dto.DashboardSummary;
import com.loanecommerce.dashboard.dto.MonthlyOrders;
import com.loanecommerce.order.Order;
import com.loanecommerce.order.OrderStatus;
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductStatus;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserStatus;

@Service
public class DashboardService {

    private static final String ZONE = "Asia/Kolkata";
    private static final java.time.ZoneId IST = java.time.ZoneId.of(ZONE);

    /** One aggregation result row: how many orders with {@code status} were created in {@code month}. */
    record Row(String month, OrderStatus status, long count) {
    }

    private final MongoTemplate mongo;
    private final Clock clock;

    public DashboardService(MongoTemplate mongo, Clock clock) {
        this.mongo = mongo;
        this.clock = clock;
    }

    public DashboardSummary summary() {
        return new DashboardSummary(
                mongo.count(new Query(), Order.class),
                countOrders(OrderStatus.PENDING),
                countOrders(OrderStatus.APPROVED),
                countOrders(OrderStatus.REJECTED),
                mongo.count(Query.query(Criteria.where("status").is(ProductStatus.ACTIVE)), Product.class),
                // An agent is a user with an agentProfile (created under a branch) who is not blocked.
                mongo.count(Query.query(Criteria.where("status").is(UserStatus.ACTIVE)
                        .and("agentProfile").exists(true)), User.class));
    }

    /** Orders per IST calendar month for the last {@code months} months, oldest first, gaps filled with zeros. */
    public List<MonthlyOrders> ordersByMonth(int months) {
        int n = Math.min(Math.max(months, 1), 36);
        YearMonth end = YearMonth.now(clock.withZone(IST));
        var start = end.minusMonths(n - 1L).atDay(1).atStartOfDay(IST).toInstant();

        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("createdAt").gte(start)),
                Aggregation.project("status")
                        .and(DateOperators.dateOf("createdAt")
                                .withTimezone(DateOperators.Timezone.valueOf(ZONE)).toString("%Y-%m"))
                        .as("month"),
                Aggregation.group("month", "status").count().as("count"));

        List<Row> rows = new ArrayList<>();
        for (Document d : mongo.aggregate(agg, "orders", Document.class).getMappedResults()) {
            Document id = d.get("_id", Document.class);
            rows.add(new Row(id.getString("month"), OrderStatus.valueOf(id.getString("status")),
                    ((Number) d.get("count")).longValue()));
        }
        return assemble(end, n, rows);
    }

    static List<MonthlyOrders> assemble(YearMonth end, int months, List<Row> rows) {
        Map<String, Map<OrderStatus, Long>> byMonth = new HashMap<>();
        for (Row r : rows) {
            byMonth.computeIfAbsent(r.month(), k -> new EnumMap<>(OrderStatus.class)).merge(r.status(), r.count(), Long::sum);
        }
        List<MonthlyOrders> out = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            String key = end.minusMonths(i).toString(); // yyyy-MM
            Map<OrderStatus, Long> c = byMonth.getOrDefault(key, Map.of());
            long pending = c.getOrDefault(OrderStatus.PENDING, 0L);
            long approved = c.getOrDefault(OrderStatus.APPROVED, 0L);
            long rejected = c.getOrDefault(OrderStatus.REJECTED, 0L);
            out.add(new MonthlyOrders(key, pending + approved + rejected, pending, approved, rejected));
        }
        return out;
    }

    private long countOrders(OrderStatus status) {
        return mongo.count(Query.query(Criteria.where("status").is(status)), Order.class);
    }
}
