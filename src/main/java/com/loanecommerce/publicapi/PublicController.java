package com.loanecommerce.publicapi;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.util.PageUtil;
import com.loanecommerce.product.ProductSort;
import com.loanecommerce.publicapi.dto.PublicAgentResponse;
import com.loanecommerce.publicapi.dto.PublicBranchResponse;
import com.loanecommerce.publicapi.dto.PublicCategoryResponse;
import com.loanecommerce.publicapi.dto.PublicProductResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Public endpoints by design (permitAll in SecurityConfig for /api/public/**): customers browse without logging
 * in, so there is no @PreAuthorize here. All data is read-only.
 */
@RestController
@RequestMapping("/api/public")
@Tag(name = "Public")
public class PublicController {

    private final PublicCatalogService catalog;

    public PublicController(PublicCatalogService catalog) {
        this.catalog = catalog;
    }

    /** sort = newest (default) | price_asc | price_desc | name; category = category slug. */
    @GetMapping("/products")
    public PageResponse<PublicProductResponse> products(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return catalog.searchProducts(q, category, PageUtil.of(page, size, ProductSort.parse(sort).toSort()));
    }

    @GetMapping("/products/{slug}")
    public PublicProductResponse product(@PathVariable String slug) {
        return catalog.getProduct(slug);
    }

    @GetMapping("/categories")
    public List<PublicCategoryResponse> categories() {
        return catalog.categories();
    }

    @GetMapping("/cities")
    public List<String> cities() {
        return catalog.cities();
    }

    @GetMapping("/branches")
    public List<PublicBranchResponse> branches(@RequestParam(required = false) String city) {
        return catalog.branches(city);
    }

    /** branch = branch id or branch code. */
    @GetMapping("/agents")
    public List<PublicAgentResponse> agents(@RequestParam(required = false) String city,
            @RequestParam(required = false) String branch) {
        return catalog.agents(city, branch);
    }
}
