package com.loanecommerce.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

class PublicApiIT extends AbstractIntegrationTest {

    private String admin;
    private String categoryId;

    @BeforeEach
    void seedData() throws Exception {
        admin = adminToken();
        categoryId = postJson(admin, "/api/admin/categories", Map.of("name", "Home Appliances"), 201).get("id").asText();
    }

    private JsonNode product(String sku, String name, String price, String status) throws Exception {
        return postJson(admin, "/api/admin/products", Map.of("sku", sku, "name", name, "categoryId", categoryId,
                "price", new BigDecimal(price), "status", status), 201);
    }

    @Test
    void publicCatalog_showsOnlyActiveProducts_withoutAnyLogin() throws Exception {
        product("a-1", "Washing Machine", "20000.00", "ACTIVE");
        product("a-2", "Draft Fridge", "30000.00", "DRAFT");
        product("a-3", "Old Mixer", "3000.00", "INACTIVE");

        JsonNode page = getJson(null, "/api/public/products", 200);

        assertThat(page.get("totalElements").asInt()).isEqualTo(1);
        JsonNode item = page.get("content").get(0);
        assertThat(item.get("name").asText()).isEqualTo("Washing Machine");
        assertThat(item.get("slug").asText()).isEqualTo("washing-machine");
        assertThat(item.has("createdBy")).isFalse();
        assertThat(item.has("status")).isFalse();

        getJson(null, "/api/public/products/washing-machine", 200);
        getJson(null, "/api/public/products/draft-fridge", 404);
    }

    @Test
    void searchSortAndCategoryFilterWork() throws Exception {
        product("b-1", "Blue Fan", "1500.00", "ACTIVE");
        product("b-2", "Red Fan", "900.00", "ACTIVE");
        product("b-3", "Toaster", "2500.00", "ACTIVE");

        JsonNode cheapFirst = getJson(null, "/api/public/products?sort=price_asc", 200).get("content");
        assertThat(cheapFirst.findValuesAsText("name")).containsExactly("Red Fan", "Blue Fan", "Toaster");

        JsonNode dearFirst = getJson(null, "/api/public/products?sort=price_desc", 200).get("content");
        assertThat(dearFirst.findValuesAsText("name")).containsExactly("Toaster", "Blue Fan", "Red Fan");

        assertThat(getJson(null, "/api/public/products?q=fan", 200).get("totalElements").asInt()).isEqualTo(2);
        assertThat(getJson(null, "/api/public/products?category=home-appliances", 200).get("totalElements").asInt())
                .isEqualTo(3);
        getJson(null, "/api/public/products?category=does-not-exist", 404);

        JsonNode firstPage = getJson(null, "/api/public/products?sort=name&size=2&page=0", 200);
        assertThat(firstPage.get("content")).hasSize(2);
        assertThat(firstPage.get("totalPages").asInt()).isEqualTo(2);
    }

    @Test
    void parentCategoryIncludesSubCategoryProducts() throws Exception {
        String sub = postJson(admin, "/api/admin/categories",
                Map.of("name", "Fans", "parentId", categoryId), 201).get("id").asText();
        postJson(admin, "/api/admin/products", Map.of("sku", "c-1", "name", "Ceiling Fan", "categoryId", sub,
                "price", new BigDecimal("1800.00"), "status", "ACTIVE"), 201);

        assertThat(getJson(null, "/api/public/products?category=home-appliances", 200).get("totalElements").asInt())
                .isEqualTo(1);
        assertThat(getJson(null, "/api/public/categories", 200)).hasSize(2);
    }

    @Test
    void publicAgents_exposeOnlyPublicContactFields_andOnlyForActiveOptedInAgents() throws Exception {
        String branchId = postJson(admin, "/api/admin/branches", Map.of("name", "Chennai Main", "code", "chn01",
                "city", "Chennai", "state", "Tamil Nadu"), 201).get("id").asText();
        String otherBranch = postJson(admin, "/api/admin/branches", Map.of("name", "Madurai Main", "code", "mdu01",
                "city", "Madurai", "state", "Tamil Nadu"), 201).get("id").asText();

        addAgent(branchId, "Visible Vani", "9000000021", "login-vani@example.com", true);
        addAgent(branchId, "Hidden Hari", "9000000022", null, false);
        String blockedId = addAgent(branchId, "Blocked Bala", "9000000023", null, true);
        addAgent(otherBranch, "Madurai Mani", "9000000024", null, true);
        postJson(admin, "/api/admin/users/" + blockedId + "/block", null, 200);

        JsonNode chennai = getJson(null, "/api/public/agents?city=Chennai", 200);
        assertThat(chennai).hasSize(1);
        assertThat(chennai.get(0).get("name").asText()).isEqualTo("Visible Vani");
        assertThat(chennai.get(0).get("publicMobile").asText()).isEqualTo("+919111111111");

        String raw = json.writeValueAsString(chennai);
        assertThat(raw).doesNotContain("9000000021").doesNotContain("login-vani@example.com")
                .doesNotContain("permissions").doesNotContain("status");

        assertThat(getJson(null, "/api/public/agents", 200)).hasSize(2); // Vani + Mani
        assertThat(getJson(null, "/api/public/agents?branch=MDU01", 200)).hasSize(1);
        assertThat(getJson(null, "/api/public/cities", 200)).hasSize(2);
        assertThat(getJson(null, "/api/public/branches?city=chennai", 200)).hasSize(1);
    }

    private String addAgent(String branchId, String name, String mobile, String email, boolean show) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", name);
        body.put("mobile", mobile);
        if (email != null) {
            body.put("email", email);
        }
        body.put("permissions", List.of("ORDER_CREATE"));
        body.put("agentProfile", Map.of("designation", "Loan Officer", "publicMobile", "9111111111",
                "publicEmail", name.replace(" ", "").toLowerCase() + "@public.example.com", "whatsapp", "9222222222",
                "showOnWebsite", show));
        return postJson(admin, "/api/admin/branches/" + branchId + "/agents", body, 201).get("id").asText();
    }

    @Test
    void imageUpload_rejectsNonImagesAndOversizedFiles_beforeTouchingStorage() throws Exception {
        var fake = new org.springframework.mock.web.MockMultipartFile("file", "evil.jpg", "image/jpeg",
                "<script>alert(1)</script>".getBytes());
        var res = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/admin/images").file(fake).header("Authorization", "Bearer " + admin)).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(res.getResponse().getContentAsString()).contains("INVALID_IMAGE_TYPE");

        byte[] big = new byte[5 * 1024 * 1024 + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;
        var tooBig = new org.springframework.mock.web.MockMultipartFile("file", "big.jpg", "image/jpeg", big);
        var res2 = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/admin/images").file(tooBig).header("Authorization", "Bearer " + admin)).andReturn();
        assertThat(res2.getResponse().getStatus()).isEqualTo(400);
        assertThat(res2.getResponse().getContentAsString()).contains("IMAGE_TOO_LARGE");
    }
}
