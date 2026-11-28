package com.loanecommerce.common.sequence;

import java.time.Year;
import java.time.ZoneId;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** Atomic sequence generator backed by the "counters" collection (single $inc upsert, race-free). */
@Service
public class CounterService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final MongoTemplate mongo;

    public CounterService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public long next(String name) {
        Counter c = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(name)),
                new Update().inc("seq", 1),
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                Counter.class);
        return c.getSeq();
    }

    /** e.g. CUST-000123 */
    public String nextCustomerId() {
        return String.format("CUST-%06d", next("customer"));
    }

    /** e.g. ORD-2026-000045 (numbering restarts each calendar year, IST). */
    public String nextOrderNo() {
        int year = Year.now(IST).getValue();
        return String.format("ORD-%d-%06d", year, next("order-" + year));
    }
}
