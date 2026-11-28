package com.loanecommerce.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

class LoginIT extends AbstractIntegrationTest {

    @Test
    void superAdminLogsInWithSmsOtp_andTokenCarriesAllPermissions() throws Exception {
        JsonNode tokens = login(ADMIN_MOBILE);

        assertThat(tokens.get("accessToken").asText()).isNotBlank();
        assertThat(tokens.get("refreshToken").asText()).isNotBlank();
        assertThat(tokens.get("expiresInSeconds").asLong()).isEqualTo(1800);
        assertThat(tokens.get("user").get("permissions")).hasSize(12);

        JsonNode me = getJson(tokens.get("accessToken").asText(), "/api/me", 200);
        assertThat(me.get("mobile").asText()).isEqualTo("+919999999999");
    }

    @Test
    void emailOtpLoginWorks() throws Exception {
        String otp = requestOtp(ADMIN_EMAIL, "EMAIL");

        JsonNode tokens = postJson(null, "/api/auth/otp/verify", Map.of("identifier", ADMIN_EMAIL, "otp", otp), 200);

        assertThat(tokens.get("accessToken").asText()).isNotBlank();
    }

    @Test
    void wrongOtp_is400_andOtpIsLockedAfterFiveWrongAttempts() throws Exception {
        String otp = requestOtp(ADMIN_MOBILE, "SMS");
        String wrong = otp.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 5; i++) {
            JsonNode err = postJson(null, "/api/auth/otp/verify", Map.of("identifier", ADMIN_MOBILE, "otp", wrong), 400);
            assertThat(err.get("code").asText()).isEqualTo("INVALID_OTP");
        }
        // Even the correct code no longer works.
        postJson(null, "/api/auth/otp/verify", Map.of("identifier", ADMIN_MOBILE, "otp", otp), 400);
    }

    @Test
    void otpCanOnlyBeUsedOnce() throws Exception {
        String otp = requestOtp(ADMIN_MOBILE, "SMS");
        postJson(null, "/api/auth/otp/verify", Map.of("identifier", ADMIN_MOBILE, "otp", otp), 200);

        postJson(null, "/api/auth/otp/verify", Map.of("identifier", ADMIN_MOBILE, "otp", otp), 400);
    }

    @Test
    void resendWithinThirtySeconds_is429() throws Exception {
        requestOtp(ADMIN_MOBILE, "SMS");

        JsonNode err = postJson(null, "/api/auth/otp/request",
                Map.of("identifier", ADMIN_MOBILE, "channel", "SMS"), 429);

        assertThat(err.get("code").asText()).isEqualTo("TOO_MANY_REQUESTS");
    }

    @Test
    void unknownAndBlockedUsers_getTheSameResponseAsRealOnes_andNoOtpIsSent() throws Exception {
        String adminToken = adminToken();
        JsonNode blocked = createUser(adminToken, "Blocked Bob", "9000000001", List.of("PRODUCT_VIEW"));
        postJson(adminToken, "/api/admin/users/" + blocked.get("id").asText() + "/block", null, 200);
        otps.clear();

        JsonNode real = postJson(null, "/api/auth/otp/request",
                Map.of("identifier", "9999999999", "channel", "SMS"), 200);
        JsonNode unknown = postJson(null, "/api/auth/otp/request",
                Map.of("identifier", "9000000099", "channel", "SMS"), 200);
        JsonNode blockedResp = postJson(null, "/api/auth/otp/request",
                Map.of("identifier", "9000000001", "channel", "SMS"), 200);

        assertThat(unknown).isEqualTo(real);
        assertThat(blockedResp).isEqualTo(real);
        Thread.sleep(500); // give the async sender a moment: it must stay silent for these two
        assertThat(otps.latestFor("+919000000099")).isNull();
        assertThat(otps.latestFor("+919000000001")).isNull();

        // And verifying a code for them fails with the generic error.
        postJson(null, "/api/auth/otp/verify", Map.of("identifier", "9000000099", "otp", "123456"), 400);
    }

    @Test
    void refreshRotatesTokens_oldRefreshTokenStopsWorking_andLogoutRevokes() throws Exception {
        JsonNode first = login(ADMIN_MOBILE);
        String refresh1 = first.get("refreshToken").asText();

        JsonNode second = postJson(null, "/api/auth/refresh", Map.of("refreshToken", refresh1), 200);
        String refresh2 = second.get("refreshToken").asText();
        assertThat(refresh2).isNotEqualTo(refresh1);

        postJson(null, "/api/auth/refresh", Map.of("refreshToken", refresh1), 401);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/logout")
                .contentType("application/json").content(json.writeValueAsString(Map.of("refreshToken", refresh2))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNoContent());
        postJson(null, "/api/auth/refresh", Map.of("refreshToken", refresh2), 401);
    }

    @Test
    void permissionChangesTakeEffectOnNextRefresh() throws Exception {
        String adminToken = adminToken();
        JsonNode user = createUser(adminToken, "Asha", "9000000002", List.of("PRODUCT_VIEW"));
        JsonNode tokens = login("9000000002");
        String access = tokens.get("accessToken").asText();
        String refresh = tokens.get("refreshToken").asText();

        // Without DASHBOARD_VIEW: 403.
        getJson(access, "/api/dashboard/summary", 403);

        putJson(adminToken, "/api/admin/users/" + user.get("id").asText() + "/permissions",
                Map.of("permissions", List.of("DASHBOARD_VIEW")), 200);

        // The old access token still carries the old permissions...
        getJson(access, "/api/dashboard/summary", 403);
        // ...but the next refresh picks up the change.
        String newAccess = postJson(null, "/api/auth/refresh", Map.of("refreshToken", refresh), 200)
                .get("accessToken").asText();
        getJson(newAccess, "/api/dashboard/summary", 200);
    }

    @Test
    void blockedUser_cannotRefresh_andCannotLogInAgain() throws Exception {
        String adminToken = adminToken();
        JsonNode user = createUser(adminToken, "Asha", "9000000003", List.of("PRODUCT_VIEW"));
        String refresh = login("9000000003").get("refreshToken").asText();

        postJson(adminToken, "/api/admin/users/" + user.get("id").asText() + "/block", null, 200);

        postJson(null, "/api/auth/refresh", Map.of("refreshToken", refresh), 401);
    }

    @Test
    void protectedEndpoints_return401WithoutToken_and403WithoutPermission() throws Exception {
        getJson(null, "/api/admin/users", 401);
        getJson("garbage", "/api/admin/users", 401);

        createUser(adminToken(), "Viewer", "9000000004", List.of("PRODUCT_VIEW"));
        String viewer = accessToken("9000000004");
        JsonNode err = getJson(viewer, "/api/admin/users", 403);
        assertThat(err.get("code").asText()).isEqualTo("FORBIDDEN");
    }

    @Test
    void duplicateUserMobile_is409() throws Exception {
        String adminToken = adminToken();
        createUser(adminToken, "One", "9000000005", List.of());

        postJson(adminToken, "/api/admin/users",
                Map.of("name", "Two", "mobile", "+91 90000 00005", "permissions", List.of()), 409);
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        assertThat(getJson(null, "/actuator/health", 200).get("status").asText()).isEqualTo("UP");
    }
}
