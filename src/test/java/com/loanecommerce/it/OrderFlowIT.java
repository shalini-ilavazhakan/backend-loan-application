package com.loanecommerce.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

class OrderFlowIT extends AbstractIntegrationTest {

    private static final List<String> AGENT_PERMS =
            List.of("ORDER_CREATE", "ORDER_VIEW_OWN", "CUSTOMER_ADD", "CUSTOMER_VIEW", "PRODUCT_VIEW");
    private static final List<String> APPROVER_PERMS = List.of("ORDER_APPROVE", "ORDER_VIEW_ALL", "DASHBOARD_VIEW");

    private String admin;
    private String agent1;
    private String agent2;
    private String approver;
    private String productId;
    private String customerId;

    @BeforeEach
    void seedData() throws Exception {
        admin = adminToken();
        createUser(admin, "Agent One", "9000000011", AGENT_PERMS);
        createUser(admin, "Agent Two", "9000000012", AGENT_PERMS);
        createUser(admin, "Approver", "9000000013", APPROVER_PERMS);
        agent1 = accessToken("9000000011");
        agent2 = accessToken("9000000012");
        approver = accessToken("9000000013");

        String categoryId = postJson(admin, "/api/admin/categories", Map.of("name", "Electronics"), 201)
                .get("id").asText();
        JsonNode product = postJson(admin, "/api/admin/products", Map.of(
                "sku", "tv-43", "name", "Smart TV 43", "categoryId", categoryId,
                "price", new BigDecimal("29999.50"), "status", "ACTIVE"), 201);
        productId = product.get("id").asText();

        customerId = postJson(agent1, "/api/customers", Map.of("name", "Ravi Kumar", "mobile", "9876543210"), 201)
                .get("customerId").asText();
    }

    /** Fills the cart and places an order as the given agent; returns the created order. */
    private JsonNode placeOrder(String agentToken, int quantity) throws Exception {
        putJson(agentToken, "/api/cart",
                Map.of("items", List.of(Map.of("productId", productId, "quantity", quantity)),
                        "customerId", customerId), 200);
        return postJson(agentToken, "/api/orders", Map.of("notes", "urgent"), 201);
    }

    @Test
    void customerIdIsGenerated_andDuplicateMobileIs409() throws Exception {
        assertThat(customerId).isEqualTo("CUST-000001");

        JsonNode err = postJson(agent1, "/api/customers", Map.of("name", "Other", "mobile", "+91 98765 43210"), 409);

        assertThat(err.get("code").asText()).isEqualTo("DUPLICATE_MOBILE");
        assertThat(err.get("message").asText()).contains("already exists");
        assertThat(getJson(agent2, "/api/customers/search?mobile=9876543210", 200).get("customerId").asText())
                .isEqualTo(customerId);
    }

    @Test
    void agentPlacesOrder_itIsPendingWithSnapshots_andTheCartIsCleared() throws Exception {
        JsonNode order = placeOrder(agent1, 2);

        assertThat(order.get("status").asText()).isEqualTo("PENDING");
        assertThat(order.get("orderNo").asText()).matches("ORD-\\d{4}-000001");
        assertThat(order.get("customer").get("name").asText()).isEqualTo("Ravi Kumar");
        assertThat(order.get("customer").get("mobile").asText()).isEqualTo("+919876543210");
        assertThat(order.get("items").get(0).get("sku").asText()).isEqualTo("TV-43");
        assertThat(order.get("totalAmount").decimalValue()).isEqualByComparingTo("59999.00");
        assertThat(order.get("statusHistory")).hasSize(1);
        assertThat(order.get("agentName").asText()).isEqualTo("Agent One");

        JsonNode cart = getJson(agent1, "/api/cart", 200);
        assertThat(cart.get("items")).isEmpty();
        // The order keeps its snapshot even if the product is later changed.
        postJson(agent1, "/api/orders", null, 400); // nothing left in the cart
    }

    @Test
    void placingWithoutCustomer_is400_andTheCartSurvives() throws Exception {
        postJson(agent1, "/api/cart/items", Map.of("productId", productId, "quantity", 1), 200);

        JsonNode err = postJson(agent1, "/api/orders", null, 400);

        assertThat(err.get("code").asText()).isEqualTo("CUSTOMER_REQUIRED");
        assertThat(getJson(agent1, "/api/cart", 200).get("items")).hasSize(1);
    }

    @Test
    void approverApproves_historyAndAuditAreRecorded_andASecondDecisionIs409() throws Exception {
        String orderId = placeOrder(agent1, 1).get("id").asText();

        JsonNode approved = postJson(approver, "/api/orders/" + orderId + "/approve", null, 200);

        assertThat(approved.get("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.get("decidedAt").asText()).isNotBlank();
        assertThat(approved.get("statusHistory")).hasSize(2);
        assertThat(approved.get("statusHistory").get(1).get("status").asText()).isEqualTo("APPROVED");

        JsonNode again = postJson(approver, "/api/orders/" + orderId + "/approve", null, 409);
        assertThat(again.get("code").asText()).isEqualTo("ORDER_NOT_PENDING");
        postJson(approver, "/api/orders/" + orderId + "/reject", Map.of("reason", "too late"), 409);

        JsonNode audit = getJson(admin, "/api/admin/audit-logs?entity=order&entityId=" + orderId, 200);
        List<String> actions = audit.get("content").findValuesAsText("action");
        assertThat(actions).contains("ORDER_PLACED", "ORDER_APPROVED");
    }

    @Test
    void approverRejects_reasonIsRequired_andIsStored() throws Exception {
        String orderId = placeOrder(agent1, 1).get("id").asText();

        postJson(approver, "/api/orders/" + orderId + "/reject", Map.of(), 400);
        postJson(approver, "/api/orders/" + orderId + "/reject", Map.of("reason", "  "), 400);
        assertThat(getJson(approver, "/api/orders/" + orderId, 200).get("status").asText()).isEqualTo("PENDING");

        JsonNode rejected = postJson(approver, "/api/orders/" + orderId + "/reject",
                Map.of("reason", "Income proof missing"), 200);

        assertThat(rejected.get("status").asText()).isEqualTo("REJECTED");
        assertThat(rejected.get("statusHistory").get(1).get("reason").asText()).isEqualTo("Income proof missing");
        postJson(approver, "/api/orders/" + orderId + "/approve", null, 409);
    }

    @Test
    void agentsCannotApproveOrReject() throws Exception {
        String orderId = placeOrder(agent1, 1).get("id").asText();

        postJson(agent1, "/api/orders/" + orderId + "/approve", null, 403);
        postJson(agent1, "/api/orders/" + orderId + "/reject", Map.of("reason", "x"), 403);
        assertThat(getJson(agent1, "/api/orders/" + orderId, 200).get("status").asText()).isEqualTo("PENDING");
    }

    @Test
    void agentCannotSeeAnotherAgentsOrders() throws Exception {
        String orderId = placeOrder(agent1, 1).get("id").asText();

        // Direct access by id: 404 (not 403), so order ids cannot be probed.
        getJson(agent2, "/api/orders/" + orderId, 404);
        // Listing: only own orders, even when asking for the other agent explicitly.
        String agent1Id = getJson(agent1, "/api/me", 200).get("id").asText();
        assertThat(getJson(agent2, "/api/orders", 200).get("content")).isEmpty();
        assertThat(getJson(agent2, "/api/orders?agentId=" + agent1Id, 200).get("content")).isEmpty();
        // The owner sees it; so does someone with ORDER_VIEW_ALL.
        assertThat(getJson(agent1, "/api/orders", 200).get("content")).hasSize(1);
        assertThat(getJson(agent1, "/api/orders/" + orderId, 200).get("id").asText()).isEqualTo(orderId);
        assertThat(getJson(approver, "/api/orders", 200).get("content")).hasSize(1);
        assertThat(getJson(approver, "/api/orders/" + orderId, 200).get("id").asText()).isEqualTo(orderId);
    }

    @Test
    void ordersCanBeFilteredByStatusAndDate() throws Exception {
        String first = placeOrder(agent1, 1).get("id").asText();
        placeOrder(agent1, 3);
        postJson(approver, "/api/orders/" + first + "/approve", null, 200);

        assertThat(getJson(approver, "/api/orders?status=PENDING", 200).get("content")).hasSize(1);
        assertThat(getJson(approver, "/api/orders?status=APPROVED", 200).get("content")).hasSize(1);
        assertThat(getJson(approver, "/api/orders?status=REJECTED", 200).get("content")).isEmpty();
        assertThat(getJson(approver, "/api/orders?from=2000-01-01&to=2100-01-01", 200).get("content")).hasSize(2);
        assertThat(getJson(approver, "/api/orders?from=2000-01-01&to=2000-01-31", 200).get("content")).isEmpty();
        getJson(approver, "/api/orders?from=2026-02-01&to=2026-01-01", 400);
        assertThat(getJson(approver, "/api/orders?page=0&size=1", 200).get("totalElements").asInt()).isEqualTo(2);
    }

    @Test
    void anAgentWithoutOrderPermissions_isForbidden() throws Exception {
        createUser(admin, "No Perms", "9000000014", List.of("PRODUCT_VIEW"));
        String none = accessToken("9000000014");

        getJson(none, "/api/orders", 403);
        getJson(none, "/api/cart", 403);
        postJson(none, "/api/customers", Map.of("name", "X", "mobile", "9876543299"), 403);
    }

    @Test
    void inactiveProductCannotBeOrdered_andTheCartIsKept() throws Exception {
        putJson(agent1, "/api/cart",
                Map.of("items", List.of(Map.of("productId", productId, "quantity", 1)), "customerId", customerId), 200);
        deleteJson(admin, "/api/admin/products/" + productId, 200); // soft delete -> INACTIVE

        JsonNode err = postJson(agent1, "/api/orders", null, 409);

        assertThat(err.get("code").asText()).isEqualTo("PRODUCT_UNAVAILABLE");
        JsonNode cart = getJson(agent1, "/api/cart", 200);
        assertThat(cart.get("items")).hasSize(1);
        assertThat(cart.get("items").get(0).get("available").asBoolean()).isFalse();
    }

    @Test
    void dashboardCountsOrdersByStatus() throws Exception {
        String a = placeOrder(agent1, 1).get("id").asText();
        String b = placeOrder(agent2, 1).get("id").asText();
        placeOrder(agent1, 1);
        postJson(approver, "/api/orders/" + a + "/approve", null, 200);
        postJson(approver, "/api/orders/" + b + "/reject", Map.of("reason", "no"), 200);

        JsonNode summary = getJson(approver, "/api/dashboard/summary", 200);

        assertThat(summary.get("totalOrders").asInt()).isEqualTo(3);
        assertThat(summary.get("pendingOrders").asInt()).isEqualTo(1);
        assertThat(summary.get("approvedOrders").asInt()).isEqualTo(1);
        assertThat(summary.get("rejectedOrders").asInt()).isEqualTo(1);
        assertThat(summary.get("activeProducts").asInt()).isEqualTo(1);

        JsonNode months = getJson(approver, "/api/dashboard/orders-by-month?months=3", 200);
        assertThat(months).hasSize(3);
        JsonNode current = months.get(2);
        assertThat(current.get("total").asInt()).isEqualTo(3);
        assertThat(current.get("pending").asInt()).isEqualTo(1);
        assertThat(months.get(0).get("total").asInt()).isZero();

        getJson(agent1, "/api/dashboard/summary", 403);
    }
}
