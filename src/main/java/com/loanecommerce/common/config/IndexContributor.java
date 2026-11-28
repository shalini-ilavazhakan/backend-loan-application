package com.loanecommerce.common.config;

import org.springframework.data.mongodb.core.MongoTemplate;

/** Implemented by each module to declare its MongoDB indexes in code. */
public interface IndexContributor {

    void ensureIndexes(MongoTemplate mongo);
}
