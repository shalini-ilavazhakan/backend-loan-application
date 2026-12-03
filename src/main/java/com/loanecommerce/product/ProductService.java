package com.loanecommerce.product;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.category.CategoryService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.util.SlugUtil;
import com.loanecommerce.product.dto.ProductRequest;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final MongoTemplate mongo;
    private final CategoryService categories;
    private final AuditService audit;
    private final Clock clock;

    public ProductService(ProductRepository productRepository, MongoTemplate mongo, CategoryService categories,
            AuditService audit, Clock clock) {
        this.productRepository = productRepository;
        this.mongo = mongo;
        this.categories = categories;
        this.audit = audit;
        this.clock = clock;
    }

    public Product create(ProductRequest req, String actorId) {
        String sku = normalizeSku(req.sku());
        if (productRepository.existsBySku(sku)) {
            throw new ConflictException("DUPLICATE_SKU", "A product with this SKU already exists");
        }
        if (!categories.exists(req.categoryId())) {
            throw new BadRequestException("INVALID_CATEGORY", "Category does not exist");
        }
        var now = clock.instant();
        Product saved = productRepository.save(new Product(null, sku, req.name().trim(),
                SlugUtil.unique(req.name(), productRepository::existsBySlug), blankToNull(req.description()),
                req.categoryId(), req.price(), cleanImages(req.images()), cleanSpecs(req.specs()),
                req.status() == null ? ProductStatus.DRAFT : req.status(), actorId, now, now));
        audit.log(actorId, "PRODUCT_CREATED", "product", saved.id(), Map.of("sku", sku));
        return saved;
    }

    public Product update(String id, ProductRequest req, String actorId) {
        Product current = get(id);
        String sku = normalizeSku(req.sku());
        if (!sku.equals(current.sku()) && productRepository.existsBySku(sku)) {
            throw new ConflictException("DUPLICATE_SKU", "A product with this SKU already exists");
        }
        if (!req.categoryId().equals(current.categoryId()) && !categories.exists(req.categoryId())) {
            throw new BadRequestException("INVALID_CATEGORY", "Category does not exist");
        }
        // Slug stays stable on rename so public product links keep working.
        Product saved = productRepository.save(new Product(id, sku, req.name().trim(), current.slug(),
                blankToNull(req.description()), req.categoryId(), req.price(), cleanImages(req.images()),
                cleanSpecs(req.specs()), req.status() == null ? current.status() : req.status(),
                current.createdBy(), current.createdAt(), clock.instant()));
        audit.log(actorId, "PRODUCT_UPDATED", "product", id, Map.of("sku", sku));
        return saved;
    }

    /**
     * Products are soft-deleted (INACTIVE) rather than removed, because past orders keep a snapshot
     * that refers to them.
     */
    public Product deactivate(String id, String actorId) {
        Product current = get(id);
        if (current.status() == ProductStatus.INACTIVE) {
            return current;
        }
        Product saved = productRepository.save(new Product(id, current.sku(), current.name(), current.slug(),
                current.description(), current.categoryId(), current.price(), current.images(), current.specs(),
                ProductStatus.INACTIVE, current.createdBy(), current.createdAt(), clock.instant()));
        audit.log(actorId, "PRODUCT_DEACTIVATED", "product", id, Map.of("sku", current.sku()));
        return saved;
    }

    public Product get(String id) {
        return productRepository.findById(id).orElseThrow(() -> new NotFoundException("Product not found"));
    }

    public Product getActiveBySlug(String slug) {
        return productRepository.findBySlugAndStatus(slug, ProductStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Product not found"));
    }

    /** Admin listing: any status, optional filters. */
    public Page<Product> adminSearch(String q, String categoryId, ProductStatus status, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        if (status != null) {
            filters.add(Criteria.where("status").is(status));
        }
        if (categoryId != null && !categoryId.isBlank()) {
            filters.add(Criteria.where("categoryId").in(categories.idsWithDescendants(categoryId)));
        }
        addTextFilter(filters, q);
        return run(filters, pageable);
    }

    /** Public listing: ACTIVE products in active categories only. */
    public Page<Product> publicSearch(String q, String categorySlug, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("status").is(ProductStatus.ACTIVE));
        if (categorySlug != null && !categorySlug.isBlank()) {
            Set<String> ids = categories.idsWithDescendants(categories.requireActiveBySlug(categorySlug).id());
            filters.add(Criteria.where("categoryId").in(ids));
        }
        addTextFilter(filters, q);
        return run(filters, pageable);
    }

    /** Live products by id, for the cart and order modules (phase 4). */
    public List<Product> findAllById(Iterable<String> ids) {
        return productRepository.findAllById(ids);
    }

    private void addTextFilter(List<Criteria> filters, String q) {
        if (q == null || q.isBlank()) {
            return;
        }
        String regex = Pattern.quote(q.trim());
        filters.add(new Criteria().orOperator(
                Criteria.where("name").regex(regex, "i"),
                Criteria.where("sku").regex(regex, "i"),
                Criteria.where("description").regex(regex, "i")));
    }

    private Page<Product> run(List<Criteria> filters, Pageable pageable) {
        // Mongo rejects an empty $and, so an unfiltered admin listing must use a plain query.
        Query base = filters.isEmpty() ? new Query() : new Query(new Criteria().andOperator(filters));
        long total = mongo.count(Query.of(base).limit(-1).skip(-1), Product.class);
        List<Product> content = mongo.find(Query.of(base).with(pageable), Product.class);
        return PageableExecutionUtils.getPage(content, pageable, () -> total);
    }

    private static String normalizeSku(String sku) {
        return sku.trim().toUpperCase();
    }

    private static List<String> cleanImages(List<String> images) {
        return images == null ? List.of() : images.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static Map<String, String> cleanSpecs(Map<String, String> specs) {
        Map<String, String> out = new LinkedHashMap<>();
        if (specs != null) {
            specs.forEach((k, v) -> out.put(k.trim(), v == null ? "" : v.trim()));
        }
        return out;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
