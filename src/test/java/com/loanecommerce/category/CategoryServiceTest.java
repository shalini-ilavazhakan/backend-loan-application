package com.loanecommerce.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.category.dto.CategoryRequest;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock CategoryRepository repo;
    @Mock AuditService audit;
    @Mock CategoryUsage usage;

    private CategoryService service;

    @BeforeEach
    void setUp() {
        service = new CategoryService(repo, audit, usage);
    }

    private static Category cat(String id, String parent) {
        return new Category(id, id, id, parent, true);
    }

    @Test
    void create_generatesUniqueSlug() {
        when(repo.existsBySlug("home-appliances")).thenReturn(true);
        when(repo.existsBySlug("home-appliances-2")).thenReturn(false);
        when(repo.save(any(Category.class))).thenAnswer(i -> i.getArgument(0));

        Category created = service.create(new CategoryRequest("Home Appliances", null, null), "admin");

        assertEquals("home-appliances-2", created.slug());
        assertEquals(true, created.isActive());
    }

    @Test
    void update_keepsSlugStable() {
        when(repo.findById("c1")).thenReturn(Optional.of(new Category("c1", "Old", "old-slug", null, true)));
        when(repo.save(any(Category.class))).thenAnswer(i -> i.getArgument(0));

        Category updated = service.update("c1", new CategoryRequest("New Name", null, null), "admin");

        assertEquals("New Name", updated.name());
        assertEquals("old-slug", updated.slug());
    }

    @Test
    void descendants_includeAllLevels() {
        when(repo.findByParentId("a")).thenReturn(List.of(cat("b", "a"), cat("c", "a")));
        when(repo.findByParentId("b")).thenReturn(List.of(cat("d", "b")));
        when(repo.findByParentId("c")).thenReturn(List.of());
        when(repo.findByParentId("d")).thenReturn(List.of());

        assertEquals(Set.of("a", "b", "c", "d"), service.idsWithDescendants("a"));
    }

    @Test
    void cannotMoveCategoryUnderItsOwnDescendant() {
        when(repo.findById("a")).thenReturn(Optional.of(cat("a", null)));
        when(repo.findById("b")).thenReturn(Optional.of(cat("b", "a")));
        when(repo.findByParentId("a")).thenReturn(List.of(cat("b", "a")));
        when(repo.findByParentId("b")).thenReturn(List.of());

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.update("a", new CategoryRequest("A", "b", null), "admin"));

        assertEquals("INVALID_PARENT", ex.getCode());
        verify(repo, never()).save(any());
    }

    @Test
    void cannotBeItsOwnParent() {
        when(repo.findById("a")).thenReturn(Optional.of(cat("a", null)));

        assertThrows(BadRequestException.class,
                () -> service.update("a", new CategoryRequest("A", "a", null), "admin"));
    }

    @Test
    void delete_blockedWhenCategoryHasChildren() {
        when(repo.findById("a")).thenReturn(Optional.of(cat("a", null)));
        when(repo.findByParentId("a")).thenReturn(List.of(cat("b", "a")));

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete("a", "admin"));

        assertEquals("CATEGORY_HAS_CHILDREN", ex.getCode());
        verify(repo, never()).deleteById(any());
    }

    @Test
    void delete_blockedWhenProductsUseIt() {
        when(repo.findById("a")).thenReturn(Optional.of(cat("a", null)));
        when(repo.findByParentId("a")).thenReturn(List.of());
        when(usage.isCategoryUsed("a")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete("a", "admin"));

        assertEquals("CATEGORY_IN_USE", ex.getCode());
    }

    @Test
    void delete_succeedsForUnusedLeaf() {
        when(repo.findById("a")).thenReturn(Optional.of(cat("a", null)));
        when(repo.findByParentId("a")).thenReturn(List.of());
        when(usage.isCategoryUsed("a")).thenReturn(false);

        service.delete("a", "admin");

        verify(repo).deleteById("a");
    }
}
