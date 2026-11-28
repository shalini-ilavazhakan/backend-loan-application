package com.loanecommerce.customer;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface CustomerRepository extends MongoRepository<Customer, String> {

    Optional<Customer> findByMobile(String mobile);

    Optional<Customer> findByCustomerId(String customerId);
}
