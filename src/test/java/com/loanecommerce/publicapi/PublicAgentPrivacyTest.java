package com.loanecommerce.publicapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loanecommerce.branch.AgentService;
import com.loanecommerce.branch.Branch;
import com.loanecommerce.branch.BranchService;
import com.loanecommerce.category.CategoryService;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.publicapi.dto.PublicAgentResponse;
import com.loanecommerce.user.AgentProfile;
import com.loanecommerce.user.Permission;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserStatus;

class PublicAgentPrivacyTest {

    private final BranchService branches = mock(BranchService.class);
    private final AgentService agents = mock(AgentService.class);
    private final PublicCatalogService catalog =
            new PublicCatalogService(mock(ProductService.class), mock(CategoryService.class), branches, agents);

    private static final Branch CHENNAI = new Branch("b1", "Chennai Main", "CHN01", "Chennai", "TN", "Addr", true);
    private static final Branch MADURAI = new Branch("b2", "Madurai Main", "MDU01", "Madurai", "TN", "Addr", true);

    private static User agent(String name, String branchId) {
        User u = new User();
        u.setId("secret-user-id");
        u.setName(name);
        u.setMobile("+919000000001");          // private login mobile
        u.setEmail("login-private@example.com"); // private login email
        u.setStatus(UserStatus.ACTIVE);
        u.setPermissions(Set.of(Permission.ORDER_APPROVE));
        u.setBranchId(branchId);
        u.setAgentProfile(new AgentProfile("Loan Officer", "+919111111111", "public@example.com",
                "+919222222222", "https://img/x.jpg", true));
        return u;
    }

    @Test
    void publicAgentJson_neverContainsLoginDetailsIdOrPermissions() throws Exception {
        when(branches.listActiveByCity(null)).thenReturn(List.of(CHENNAI));
        when(agents.publicAgents(List.of(CHENNAI))).thenReturn(List.of(agent("Asha", "b1")));

        List<PublicAgentResponse> result = catalog.agents(null, null);
        String json = new ObjectMapper().writeValueAsString(result);

        assertEquals(1, result.size());
        assertTrue(json.contains("+919111111111"), "public mobile is shown");
        assertTrue(json.contains("public@example.com"), "public email is shown");
        assertFalse(json.contains("+919000000001"), "login mobile must never be exposed");
        assertFalse(json.contains("login-private@example.com"), "login email must never be exposed");
        assertFalse(json.contains("secret-user-id"), "user id must never be exposed");
        assertFalse(json.contains("ORDER_APPROVE"), "permissions must never be exposed");
        assertFalse(json.contains("ACTIVE"), "status must never be exposed");
    }

    @Test
    void branchFilter_acceptsIdOrCode_caseInsensitively() {
        when(branches.listActiveByCity(null)).thenReturn(List.of(CHENNAI, MADURAI));
        when(agents.publicAgents(List.of(MADURAI))).thenReturn(List.of(agent("Ravi", "b2")));

        assertEquals("Ravi", catalog.agents(null, "mdu01").get(0).name());
        assertEquals("Ravi", catalog.agents(null, "b2").get(0).name());
    }

    @Test
    void agentsWithoutProfile_orInInactiveBranches_areSkipped() {
        when(branches.listActiveByCity(null)).thenReturn(List.of(CHENNAI));
        User noProfile = agent("NoProfile", "b1");
        noProfile.setAgentProfile(null);
        User orphan = agent("Orphan", "inactive-branch");
        when(agents.publicAgents(List.of(CHENNAI))).thenReturn(List.of(noProfile, orphan, agent("Asha", "b1")));

        List<PublicAgentResponse> result = catalog.agents(null, null);

        assertEquals(List.of("Asha"), result.stream().map(PublicAgentResponse::name).toList());
    }
}
