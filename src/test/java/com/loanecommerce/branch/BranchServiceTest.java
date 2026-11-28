package com.loanecommerce.branch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.branch.dto.BranchRequest;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.user.UserService;

@ExtendWith(MockitoExtension.class)
class BranchServiceTest {

    @Mock BranchRepository repo;
    @Mock UserService users;
    @Mock AuditService audit;

    private BranchService service;

    @BeforeEach
    void setUp() {
        service = new BranchService(repo, users, audit);
    }

    private static Branch branch(String id, String code, String city, boolean active) {
        return new Branch(id, "Branch " + code, code, city, "TN", null, active);
    }

    @Test
    void create_upperCasesCode() {
        when(repo.existsByCode("CHN01")).thenReturn(false);
        when(repo.save(any(Branch.class))).thenAnswer(i -> i.getArgument(0));

        Branch b = service.create(new BranchRequest("Chennai Main", " chn01 ", "Chennai", "Tamil Nadu", "", null), "admin");

        assertEquals("CHN01", b.code());
        assertEquals(true, b.isActive());
        assertEquals(null, b.address());
    }

    @Test
    void create_duplicateCode_is409() {
        when(repo.existsByCode("CHN01")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create(new BranchRequest("X", "chn01", "Chennai", "TN", null, true), "admin"));
        verify(repo, never()).save(any());
    }

    @Test
    void update_keepingSameCode_isNotADuplicate() {
        when(repo.findById("b1")).thenReturn(Optional.of(branch("b1", "CHN01", "Chennai", true)));
        when(repo.save(any(Branch.class))).thenAnswer(i -> i.getArgument(0));

        Branch b = service.update("b1", new BranchRequest("Renamed", "CHN01", "Chennai", "TN", null, null), "admin");

        assertEquals("Renamed", b.name());
        assertEquals(true, b.isActive(), "isActive is kept when omitted");
        verify(repo, never()).existsByCode(any());
    }

    @Test
    void delete_blockedWhileAgentsBelongToBranch() {
        when(repo.findById("b1")).thenReturn(Optional.of(branch("b1", "CHN01", "Chennai", true)));
        when(users.countByBranchId("b1")).thenReturn(2L);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete("b1", "admin"));

        assertEquals("BRANCH_HAS_AGENTS", ex.getCode());
        verify(repo, never()).deleteById(any());
    }

    @Test
    void cities_areDistinct_sorted_andOnlyFromActiveBranches() {
        when(repo.findByIsActiveTrueOrderByNameAsc()).thenReturn(List.of(
                branch("1", "A", "Madurai", true), branch("2", "B", "chennai", true),
                branch("3", "C", "Madurai", true)));

        assertEquals(List.of("chennai", "Madurai"), service.listActiveCities());
    }

    @Test
    void cityFilter_isCaseInsensitive() {
        when(repo.findByIsActiveTrueOrderByNameAsc()).thenReturn(List.of(
                branch("1", "A", "Madurai", true), branch("2", "B", "Chennai", true)));

        List<Branch> result = service.listActiveByCity("  CHENNAI ");

        assertEquals(1, result.size());
        assertEquals("B", result.get(0).code());
    }
}
