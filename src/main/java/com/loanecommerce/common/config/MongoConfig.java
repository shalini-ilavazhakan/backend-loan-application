package com.loanecommerce.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions.BigDecimalRepresentation;

@Configuration
public class MongoConfig {

    /** Store BigDecimal as Decimal128 (instead of String) so prices and totals stay numeric in MongoDB. */
    @Bean
    MongoCustomConversions mongoCustomConversions() {
        return MongoCustomConversions.create(a -> a.bigDecimal(BigDecimalRepresentation.DECIMAL128));
    }
}
