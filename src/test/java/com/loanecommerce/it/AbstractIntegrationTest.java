package com.loanecommerce.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.DockerClientFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loanecommerce.user.SuperAdminSeeder;

/**
 * Full-stack tests: real Spring context, real security filter chain, real MongoDB in a Testcontainer.
 * Skipped automatically when Docker is not available. The database is emptied before every test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIf(value = "com.loanecommerce.it.AbstractIntegrationTest#dockerAvailable",
        disabledReason = "Docker is not available, so Testcontainers cannot start MongoDB")
public abstract class AbstractIntegrationTest {

    protected static final String ADMIN_MOBILE = "9999999999";
    protected static final String ADMIN_EMAIL = "admin@example.com";

    static boolean dockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable t) {
            return false;
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("MONGODB_URI", MongoContainerHolder::uri);
        r.add("JWT_SECRET", () -> "integration-test-secret-integration-test-secret");
        r.add("SUPER_ADMIN_MOBILE", () -> ADMIN_MOBILE);
        r.add("SUPER_ADMIN_EMAIL", () -> ADMIN_EMAIL);
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected MongoTemplate mongo;
    @Autowired protected CapturingOtpSender otps;
    @Autowired private SuperAdminSeeder seeder;

    @BeforeEach
    void resetDatabase() {
        // Documents only; indexes survive. Also resets rate limits, OTP cooldowns and counters.
        for (String name : mongo.getCollectionNames()) {
            mongo.remove(new Query(), name);
        }
        otps.clear();
        seeder.run(null);
    }

    // ---------- HTTP helpers ----------

    protected JsonNode send(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        MvcResult result = mvc.perform(request).andReturn();
        assertThat(result.getResponse().getStatus())
                .as("%s %s -> %s", result.getRequest().getMethod(), result.getRequest().getRequestURI(),
                        result.getResponse().getContentAsString())
                .isEqualTo(expectedStatus);
        String body = result.getResponse().getContentAsString();
        return body.isBlank() ? json.createObjectNode() : json.readTree(body);
    }

    protected MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    protected JsonNode getJson(String token, String path, int status) throws Exception {
        return send(withAuth(get(path), token), status);
    }

    protected JsonNode postJson(String token, String path, Object body, int status) throws Exception {
        return send(withAuth(post(path), token).contentType(MediaType.APPLICATION_JSON)
                .content(body == null ? "{}" : json.writeValueAsString(body)), status);
    }

    protected JsonNode putJson(String token, String path, Object body, int status) throws Exception {
        return send(withAuth(put(path), token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)), status);
    }

    protected JsonNode deleteJson(String token, String path, int status) throws Exception {
        return send(withAuth(delete(path), token), status);
    }

    // ---------- auth helpers ----------

    /** Requests an OTP for a mobile number or email and returns the code the (test) sender received. */
    protected String requestOtp(String identifier, String channel) throws Exception {
        postJson(null, "/api/auth/otp/request", Map.of("identifier", identifier, "channel", channel), 200);
        // Tests always pass a bare 10-digit mobile or a lower-case email.
        String destination = identifier.contains("@") ? identifier : "+91" + identifier;
        await().atMost(Duration.ofSeconds(5)).until(() -> otps.latestFor(destination) != null);
        return otps.latestFor(destination);
    }

    /** Full login by SMS OTP. Returns the whole token response. */
    protected JsonNode login(String mobile) throws Exception {
        String otp = requestOtp(mobile, "SMS");
        return postJson(null, "/api/auth/otp/verify", Map.of("identifier", mobile, "otp", otp), 200);
    }

    protected String accessToken(String mobile) throws Exception {
        return login(mobile).get("accessToken").asText();
    }

    protected String adminToken() throws Exception {
        return accessToken(ADMIN_MOBILE);
    }

    /** Creates a user as the super admin and returns the created user's JSON. */
    protected JsonNode createUser(String adminToken, String name, String mobile, List<String> permissions)
            throws Exception {
        return postJson(adminToken, "/api/admin/users",
                Map.of("name", name, "mobile", mobile, "permissions", permissions), 201);
    }
}
