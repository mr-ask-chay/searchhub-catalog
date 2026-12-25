package com.codewalnut.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final Pattern ASCII_DIGITS = Pattern.compile("^[0-9]+$");

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/search")
    public ProductSearchResponse search(
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "category", required = false, defaultValue = "") String category,
            @RequestParam(name = "page", required = false) String pageParam,
            @RequestParam(name = "size", required = false) String sizeParam
    ) {
        int page = parseNonNegativeInt(pageParam, 0, "page");
        int size = parseNonNegativeInt(sizeParam, 20, "size");
        return productService.search(q, category, page, size);
    }

    private int parseNonNegativeInt(String raw, int defaultValue, String paramName) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw.isEmpty() || !ASCII_DIGITS.matcher(raw).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    paramName + " must be a non-negative integer"
            );
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    paramName + " is out of range"
            );
        }
    }
}