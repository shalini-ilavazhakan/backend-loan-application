package com.loanecommerce.it;

import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

/** One MongoDB container shared by every integration test class (started on first use, stopped by Ryuk). */
final class MongoContainerHolder {

    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));

    static {
        MONGO.start();
    }

    private MongoContainerHolder() {
    }

    static String uri() {
        return MONGO.getReplicaSetUrl("loan_it");
    }
}
