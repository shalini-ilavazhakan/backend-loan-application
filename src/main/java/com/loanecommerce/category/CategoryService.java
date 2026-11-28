package com.loanecommerce.category;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.category.dto.CategoryRequest;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.util.SlugUtil;

@Service
public class CategoryService {

    private final CategoryRepository repo;
    private final AuditService audit;
    private final CategoryUsage usage;

    public CategoryService(CategoryRepository repo, AuditService audit, CategoryUsage usage) {
        this.repo = repo;
        this.audit = audit;
        this.usage = usage;
    }

    public Category create(CategoryRequest req, String actorId) {
        validateParent(req.parentId(), null);
        String slug = SlugUtil.unique(req.name(), repo::existsBySlug);
        Category saved = repo.save(new Category(null, req.name().trim(), slug, blankToNull(req.parentId()),
                req.isActive() == null || req.isActive()));
        audit.log(actorId, "CATEGORY_CREATED", "category", saved.id(), Map.of("slug", slug));
        return saved;
    }

    public Category update(String id, CategoryRequest req, String actorId) {
        Category current = get(id);
        validateParent(req.parentId(), id);
        // The slug is kept stable on rename so existing public links keep working.
        Category saved = repo.save(new Category(id, req.name().trim(), current.slug(), blankToNull(req.parentId()),
                req.isActive() == null ? current.isActive() : req.isActive()));
        audit.log(actorId, "CATEGORY_UPDATED", "category", id, Map.of("slug", current.slug()));
        return saved;
    }

    public void delete(String id, String actorId) {
        Category c = get(id);
        if (!repo.findByParentId(id).isEmpty()) {
            throw new ConflictException("CATEGORY_HAS_CHILDREN", "Delete or move the sub-categories first");
        }
        if (usage.isCategoryUsed(id)) {
            throw new ConflictException("CATEGORY_IN_USE",
                    "Products still use this category. Deactivate it instead of deleting.");
        }
        repo.deleteById(id);
        audit.log(actorId, "CATEGORY_DELETED", "category", id, Map.of("slug", c.slug()));
    }

    public Category get(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
    }

    public List<Category> listAll() {
        return repo.findAll(Sort.by("name"));
    }

    public List<Category> listActive() {
        return repo.findByIsActiveTrueOrderByNameAsc();
    }

    public Category requireActiveBySlug(String slug) {
        return repo.findBySlug(slug).filter(Category::isActive)
                .orElseThrow(() -> new NotFoundException("Category not found"));
    }

    /** The category plus every descendant, so browsing a parent also shows its sub-categories' products. */
    public Set<String> idsWithDescendants(String id) {
        Set<String> ids = new HashSet<>();
        List<String> frontier = new ArrayList<>(List.of(id));
        while (!frontier.isEmpty()) {
            List<String> next = new ArrayList<>();
            for (String parent : frontier) {
                if (ids.add(parent)) {
                    repo.findByParentId(parent).forEach(c -> next.add(c.id()));
                }
            }
            frontier = next;
        }
        return ids;
    }

    public boolean existsAndActive(String id) {
        return repo.findById(id).map(Category::isActive).orElse(false);
    }

    public boolean exists(String id) {
        return repo.existsById(id);
    }

    private void validateParent(String parentId, String selfId) {
        if (parentId == null || parentId.isBlank()) {
            return;
        }
        if (parentId.equals(selfId)) {
            throw new BadRequestException("INVALID_PARENT", "A category cannot be its own parent");
        }
        get(parentId);
        if (selfId != null && idsWithDescendants(selfId).contains(parentId)) {
            throw new BadRequestException("INVALID_PARENT", "A category cannot be moved under its own sub-category");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
