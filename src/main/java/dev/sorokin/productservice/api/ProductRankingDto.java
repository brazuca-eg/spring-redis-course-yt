package dev.sorokin.productservice.api;

public record ProductRankingDto(
        Long productId,
        String productName,
        Double viewCount,
        Long rank
) {}
