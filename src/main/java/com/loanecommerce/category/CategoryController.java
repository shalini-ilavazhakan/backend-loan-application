package com.loanecommerce.category;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.category.dto.CategoryRequest;
import com.loanecommerce.category.dto.CategoryResponse;
import com.loanecommerce.common.security.SecurityUtils;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/categories")
@Tag(name = "Categories (admin)")
public class CategoryController {

    private final CategoryService categories;

    public CategoryController(CategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public List<CategoryResponse> list() {
        return categories.listAll().stream().map(CategoryResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public CategoryResponse get(@PathVariable String id) {
        return CategoryResponse.from(categories.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CategoryResponse.from(categories.create(req, SecurityUtils.currentUserId())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public CategoryResponse update(@PathVariable String id, @Valid @RequestBody CategoryRequest req) {
        return CategoryResponse.from(categories.update(id, req, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        categories.delete(id, SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }
}
