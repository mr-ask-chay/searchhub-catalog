package com.codewalnut.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class DataSeeder implements CommandLineRunner {

    private final MongoTemplate mongoTemplate;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    @Value("${app.seed.bulk-count:50000}")
    private int bulkCount;

    public DataSeeder(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(String... args) {
        if (!seedEnabled) {
            return;
        }
        long existing = mongoTemplate.getCollection("products").estimatedDocumentCount();
        if (existing > 0) {
            return;
        }

        List<Product> fixtures = List.of(
                createProduct("FIX-001", "Alpha Drill", Category.TOOLS, 10000, true),
                createProduct("FIX-002", "Alpha Drill", Category.TOOLS, 12000, true),
                createProduct("FIX-003", "Alpha Driver", Category.TOOLS, 9500, true),
                createProduct("FIX-004", "Alpha Hidden", Category.TOOLS, 15000, false),
                createProduct("FIX-005", "A+B Adapter", Category.ELECTRONICS, 2500, true),
                createProduct("FIX-006", "AB Adapter", Category.ELECTRONICS, 2200, true),
                createProduct("FIX-007", "Alpha Notebook", Category.OFFICE, 1500, true)
        );
        mongoTemplate.insert(fixtures, Product.class);

        Category[] categories = Category.values();
        int batchSize = 5000;
        List<Product> batch = new ArrayList<>(batchSize);

        for (int i = 1; i <= bulkCount; i++) {
            String id = String.format("ITEM-%05d", i);
            String name = "Item " + i;
            Category cat = categories[i % categories.length];
            int priceCents = 1000 + (i % 500) * 10;
            batch.add(createProduct(id, name, cat, priceCents, true));

            if (batch.size() == batchSize) {
                mongoTemplate.insert(batch, Product.class);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            mongoTemplate.insert(batch, Product.class);
        }
    }

    private Product createProduct(String id, String name, Category category, int priceCents, boolean active) {
        return new Product(id, name, name.toLowerCase(Locale.ROOT), category, priceCents, active);
    }
}