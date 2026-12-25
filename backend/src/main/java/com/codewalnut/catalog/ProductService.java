package com.codewalnut.catalog;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ProductService {

    private static final int MAX_QUERY_LENGTH = 80;
    private static final int MAX_PAGE = 1000;
    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 100;

    private final MongoTemplate mongoTemplate;

    public ProductService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public ProductSearchResponse search(String rawQ, String rawCategory, int page, int size) {
        String normalizedQ = normalizeAndValidateQuery(rawQ);
        Category category = parseCategory(rawCategory);
        validatePagination(page, size);

        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("active").is(true));

        if (!normalizedQ.isEmpty()) {
            // Escape regex metacharacters so inputs like "A+B" or ".*" match literally
            String literalPrefixRegex = "^" + Pattern.quote(normalizedQ);
            criteriaList.add(Criteria.where("nameKey").regex(literalPrefixRegex));
        }

        if (category != null) {
            criteriaList.add(Criteria.where("category").is(category));
        }

        Criteria combined = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));

        Query countQuery = new Query(combined);
        long total = mongoTemplate.count(countQuery, Product.class);

        Query pageQuery = new Query(combined)
                .with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
                .skip((long) page * size)
                .limit(size);

        List<ProductDto> items = mongoTemplate.find(pageQuery, Product.class)
                .stream()
                .map(ProductDto::from)
                .toList();

        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);

        return new ProductSearchResponse(items, page, size, total, totalPages);
    }

    String normalizeAndValidateQuery(String rawQ) {
        if (rawQ == null) {
            return "";
        }
        String trimmed = rawQ.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchParameterException(
                    "Query parameter 'q' must be at most " + MAX_QUERY_LENGTH + " characters after trimming.");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    Category parseCategory(String rawCategory) {
        if (rawCategory == null) {
            return null;
        }
        String trimmed = rawCategory.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Category.valueOf(trimmed); // Exact case-sensitive enum match
        } catch (IllegalArgumentException ex) {
            throw new InvalidSearchParameterException(
                    "Invalid category '" + trimmed + "'. Allowed values: TOOLS, OFFICE, ELECTRONICS.");
        }
    }

    void validatePagination(int page, int size) {
        if (page < 0 || page > MAX_PAGE) {
            throw new InvalidSearchParameterException(
                    "Parameter 'page' must be between 0 and " + MAX_PAGE + " inclusive.");
        }
        if (size < MIN_SIZE || size > MAX_SIZE) {
            throw new InvalidSearchParameterException(
                    "Parameter 'size' must be between " + MIN_SIZE + " and " + MAX_SIZE + " inclusive.");
        }
    }
}