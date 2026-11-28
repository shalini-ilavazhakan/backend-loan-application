package com.loanecommerce.customer;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.sequence.CounterService;
import com.loanecommerce.common.util.PhoneUtil;

@Service
public class CustomerService {

    private final CustomerRepository repo;
    private final CounterService counters;
    private final AuditService audit;
    private final Clock clock;

    public CustomerService(CustomerRepository repo, CounterService counters, AuditService audit, Clock clock) {
        this.repo = repo;
        this.counters = counters;
        this.audit = audit;
        this.clock = clock;
    }

    public Customer create(String name, String rawMobile, String actorId) {
        String mobile = PhoneUtil.normalize(rawMobile);
        Optional<Customer> existing = repo.findByMobile(mobile);
        if (existing.isPresent()) {
            throw duplicate(existing.get().customerId());
        }
        Customer saved;
        try {
            saved = repo.save(new Customer(null, counters.nextCustomerId(), name.trim(), mobile, actorId,
                    clock.instant()));
        } catch (DuplicateKeyException e) {
            // Lost a race with a concurrent request for the same mobile number.
            throw duplicate(repo.findByMobile(mobile).map(Customer::customerId).orElse(null));
        }
        audit.log(actorId, "CUSTOMER_CREATED", "customer", saved.customerId(),
                Map.of("mobile", PhoneUtil.mask(mobile)));
        return saved;
    }

    /** Exactly one of mobile / customerId must be given. */
    public Customer search(String mobile, String customerId) {
        boolean hasMobile = mobile != null && !mobile.isBlank();
        boolean hasId = customerId != null && !customerId.isBlank();
        if (hasMobile == hasId) {
            throw new BadRequestException("INVALID_SEARCH", "Provide either mobile or customerId");
        }
        return (hasMobile ? repo.findByMobile(PhoneUtil.normalize(mobile))
                : repo.findByCustomerId(customerId.trim().toUpperCase()))
                .orElseThrow(() -> new NotFoundException("Customer not found"));
    }

    public Customer getByCustomerId(String customerId) {
        return repo.findByCustomerId(customerId.trim().toUpperCase())
                .orElseThrow(() -> new NotFoundException("Customer not found"));
    }

    private static ConflictException duplicate(String existingCustomerId) {
        String suffix = existingCustomerId == null ? "" : " (" + existingCustomerId + ")";
        return new ConflictException("DUPLICATE_MOBILE",
                "A customer with this mobile number already exists" + suffix);
    }
}
