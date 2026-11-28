package com.loanecommerce.branch;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface BranchRepository extends MongoRepository<Branch, String> {

    boolean existsByCode(String code);

    Optional<Branch> findByCode(String code);

    List<Branch> findByIsActiveTrueOrderByNameAsc();
}
