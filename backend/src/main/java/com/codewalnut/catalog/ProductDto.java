package com.codewalnut.catalog;

public record ProductDto(
    String id,
    String name,
    Category category,
    int priceCents
) {
    public static ProductDto from(Product p) {
        return new ProductDto(p.getId(), p.getName(), p.getCategory(), p.getPriceCents());
    }
}