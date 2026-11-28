package com.loanecommerce.category;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface CategoryRepository extends MongoRepository<Category, String> {

    boolean existsBySlug(String slug);

    Optional<Category> findBySlug(String slug);

    List<Category> findByParentId(String parentId);

    List<Category> findByIsActiveTrueOrderByNameAsc();
}
