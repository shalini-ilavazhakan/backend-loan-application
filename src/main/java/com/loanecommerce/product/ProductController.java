package com.loanecommerce.product;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.common.util.PageUtil;
import com.loanecommerce.product.dto.ProductRequest;
import com.loanecommerce.product.dto.ProductResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/products")
@Tag(name = "Products (admin)")
public class ProductController {

    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public PageResponse<ProductResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(defaultValue = "NEWEST") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageUtil.of(page, size, ProductSort.parse(sort).toSort());
        return PageResponse.from(products.adminSearch(q, categoryId, status, pageable), ProductResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public ProductResponse get(@PathVariable String id) {
        return ProductResponse.from(products.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ProductResponse.from(products.create(req, SecurityUtils.currentUserId())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public ProductResponse update(@PathVariable String id, @Valid @RequestBody ProductRequest req) {
        return ProductResponse.from(products.update(id, req, SecurityUtils.currentUserId()));
    }

    /** Soft delete: sets the product INACTIVE so past orders keep their snapshot. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public ProductResponse deactivate(@PathVariable String id) {
        return ProductResponse.from(products.deactivate(id, SecurityUtils.currentUserId()));
    }
}
