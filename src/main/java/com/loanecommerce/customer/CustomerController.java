package com.loanecommerce.customer;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.customer.dto.CreateCustomerRequest;
import com.loanecommerce.customer.dto.CustomerResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "Customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping("/search")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    public CustomerResponse search(@RequestParam(required = false) String mobile,
            @RequestParam(required = false) String customerId) {
        return CustomerResponse.from(customers.search(mobile, customerId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CUSTOMER_ADD')")
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CreateCustomerRequest req) {
        Customer c = customers.create(req.name(), req.mobile(), SecurityUtils.currentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(CustomerResponse.from(c));
    }
}
