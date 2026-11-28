package com.loanecommerce.publicapi;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.loanecommerce.branch.AgentService;
import com.loanecommerce.branch.Branch;
import com.loanecommerce.branch.BranchService;
import com.loanecommerce.category.Category;
import com.loanecommerce.category.CategoryService;
import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.product.Product;
import com.loanecommerce.product.ProductService;
import com.loanecommerce.publicapi.dto.PublicAgentResponse;
import com.loanecommerce.publicapi.dto.PublicBranchResponse;
import com.loanecommerce.publicapi.dto.PublicCategoryResponse;
import com.loanecommerce.publicapi.dto.PublicProductResponse;

/** Read-only, login-free views over the catalog, branches and agents. */
@Service
public class PublicCatalogService {

    private final ProductService products;
    private final CategoryService categories;
    private final BranchService branches;
    private final AgentService agents;

    public PublicCatalogService(ProductService products, CategoryService categories, BranchService branches,
            AgentService agents) {
        this.products = products;
        this.categories = categories;
        this.branches = branches;
        this.agents = agents;
    }

    public PageResponse<PublicProductResponse> searchProducts(String q, String categorySlug, Pageable pageable) {
        Map<String, String> slugById = categories.listActive().stream()
                .collect(Collectors.toMap(Category::id, Category::slug));
        return PageResponse.from(products.publicSearch(q, categorySlug, pageable),
                p -> PublicProductResponse.from(p, slugById.get(p.categoryId())));
    }

    public PublicProductResponse getProduct(String slug) {
        Product p = products.getActiveBySlug(slug);
        String categorySlug = categories.listActive().stream()
                .filter(c -> c.id().equals(p.categoryId())).map(Category::slug).findFirst().orElse(null);
        return PublicProductResponse.from(p, categorySlug);
    }

    public List<PublicCategoryResponse> categories() {
        return categories.listActive().stream().map(PublicCategoryResponse::from).toList();
    }

    public List<String> cities() {
        return branches.listActiveCities();
    }

    public List<PublicBranchResponse> branches(String city) {
        return branches.listActiveByCity(city).stream().map(PublicBranchResponse::from).toList();
    }

    /**
     * ACTIVE agents with showOnWebsite=true whose branch is active, optionally filtered by city and by branch
     * (branch id or branch code). Only public contact fields are returned.
     */
    public List<PublicAgentResponse> agents(String city, String branch) {
        List<Branch> candidates = branches.listActiveByCity(city);
        if (branch != null && !branch.isBlank()) {
            String wanted = branch.trim().toLowerCase(Locale.ROOT);
            candidates = candidates.stream()
                    .filter(b -> b.id().equals(branch.trim()) || b.code().toLowerCase(Locale.ROOT).equals(wanted))
                    .toList();
        }
        Map<String, Branch> byId = candidates.stream().collect(Collectors.toMap(Branch::id, Function.identity()));
        return agents.publicAgents(candidates).stream()
                .filter(u -> u.getAgentProfile() != null && byId.containsKey(u.getBranchId()))
                .map(u -> PublicAgentResponse.from(u, byId.get(u.getBranchId())))
                .toList();
    }
}
