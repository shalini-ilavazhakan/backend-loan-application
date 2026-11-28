package com.loanecommerce.common.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** Creates every module's indexes at startup (runs before the super admin seeder). */
@Component
@Order(0)
public class IndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndexInitializer.class);

    private final List<IndexContributor> contributors;
    private final MongoTemplate mongo;

    public IndexInitializer(List<IndexContributor> contributors, MongoTemplate mongo) {
        this.contributors = contributors;
        this.mongo = mongo;
    }

    @Override
    public void run(ApplicationArguments args) {
        contributors.forEach(c -> c.ensureIndexes(mongo));
        log.info("MongoDB indexes ensured by {} contributors", contributors.size());
    }
}
