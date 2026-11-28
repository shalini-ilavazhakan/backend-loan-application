package com.loanecommerce.product;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import com.loanecommerce.category.CategoryUsage;

@Component
class ProductCategoryUsage implements CategoryUsage {

    private final MongoTemplate mongo;

    ProductCategoryUsage(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public boolean isCategoryUsed(String categoryId) {
        return mongo.exists(Query.query(Criteria.where("categoryId").is(categoryId)), Product.class);
    }
}
