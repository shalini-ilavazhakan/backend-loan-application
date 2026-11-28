package com.loanecommerce.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.category.CategoryService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.product.dto.ProductRequest;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository repo;
    @Mock MongoTemplate mongo;
    @Mock CategoryService categories;
    @Mock AuditService audit;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneOffset.UTC);
    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(repo, mongo, categories, audit, clock);
    }

    private static ProductRequest req(String sku, ProductStatus status) {
        return new ProductRequest(sku, "Samsung TV 43", "desc", "cat1", new BigDecimal("29999.00"),
                List.of(" https://img/1.jpg ", " "), Map.of(" Screen ", " 43in "), status);
    }

    @Test
    void create_defaultsToDraft_upperCasesSku_cleansInput() {
        when(repo.existsBySku("TV-43")).thenReturn(false);
        when(categories.exists("cat1")).thenReturn(true);
        when(repo.existsBySlug("samsung-tv-43")).thenReturn(false);
        when(repo.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        Product p = service.create(req("tv-43", null), "admin");

        assertEquals("TV-43", p.sku());
        assertEquals("samsung-tv-43", p.slug());
        assertEquals(ProductStatus.DRAFT, p.status());
        assertEquals(List.of("https://img/1.jpg"), p.images());
        assertEquals(Map.of("Screen", "43in"), p.specs());
        assertEquals("admin", p.createdBy());
        assertEquals(clock.instant(), p.createdAt());
    }

    @Test
    void create_duplicateSku_is409() {
        when(repo.existsBySku("TV-43")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.create(req("tv-43", null), "admin"));

        assertEquals("DUPLICATE_SKU", ex.getCode());
        verify(repo, never()).save(any());
    }

    @Test
    void create_unknownCategory_is400() {
        when(repo.existsBySku("TV-43")).thenReturn(false);
        when(categories.exists("cat1")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.create(req("tv-43", null), "admin"));

        assertEquals("INVALID_CATEGORY", ex.getCode());
    }

    @Test
    void update_keepsSlugCreatedByAndCreatedAt() {
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Product current = new Product("p1", "TV-43", "Old", "old-slug", null, "cat1", BigDecimal.TEN, List.of(),
                Map.of(), ProductStatus.ACTIVE, "creator", created, created);
        when(repo.findById("p1")).thenReturn(Optional.of(current));
        when(repo.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        Product updated = service.update("p1", req("tv-43", null), "admin");

        assertEquals("old-slug", updated.slug());
        assertEquals("creator", updated.createdBy());
        assertEquals(created, updated.createdAt());
        assertEquals(clock.instant(), updated.updatedAt());
        assertEquals(ProductStatus.ACTIVE, updated.status(), "status kept when omitted");
    }

    @Test
    void deactivate_setsInactive_andIsIdempotent() {
        Product active = new Product("p1", "TV-43", "TV", "tv", null, "cat1", BigDecimal.TEN, List.of(), Map.of(),
                ProductStatus.ACTIVE, "creator", clock.instant(), clock.instant());
        when(repo.findById("p1")).thenReturn(Optional.of(active));
        when(repo.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(ProductStatus.INACTIVE, service.deactivate("p1", "admin").status());

        Product inactive = new Product("p2", "X", "X", "x", null, "cat1", BigDecimal.TEN, List.of(), Map.of(),
                ProductStatus.INACTIVE, "creator", clock.instant(), clock.instant());
        when(repo.findById("p2")).thenReturn(Optional.of(inactive));
        service.deactivate("p2", "admin");
        verify(repo, never()).save(inactive);
    }

    @Test
    void publicLookup_hidesNonActiveProducts() {
        when(repo.findBySlugAndStatus("draft-item", ProductStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getActiveBySlug("draft-item"));
    }
}
