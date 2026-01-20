package dev.sorokin.productservice.domain.service;

import dev.sorokin.productservice.api.ProductRankingDto;
import dev.sorokin.productservice.domain.db.ProductEntity;
import dev.sorokin.productservice.domain.db.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static java.util.Collections.emptyList;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductRankingService {

    private final StringRedisTemplate redisTemplate;
    private final ProductRepository productRepository;

    private static final String RANKING_KEY_PREFIX = "ranking:views:";

    @Value("${ranking.views.ttl:2d}")
    private Duration rankingTtl;

    public void recordProductView(Long productId) {
        String key = getTodayRankingKey();
        log.info("Recording view for product: id={}, key={}", productId, key);

        Double newScore = redisTemplate.opsForZSet()
                .incrementScore(key, productId.toString(), 1);

        if (newScore != null && newScore == 1.0) {
            redisTemplate.expire(key, rankingTtl);
            log.info("Set TTL for ranking key: key={}, ttl={}", key, rankingTtl);
        }

        log.debug("View recorded: productId={}, newViewCount={}", productId, newScore);
    }

    public List<ProductRankingDto> getTopRatedProducts(int limit) {
        String key = getTodayRankingKey();
        log.debug("Getting top {} products from key={}", limit, key);

        Set<ZSetOperations.TypedTuple<String>> results = redisTemplate.opsForZSet()
                .reverseRangeWithScores(key, 0, limit - 1);

        if (CollectionUtils.isEmpty(results)) {
            log.debug("No ranking data found");
            return emptyList();
        }

        return results.stream()
                .map(tuple -> {
                    Long productId = Long.parseLong(Objects.requireNonNull(tuple.getValue()));
                    Double viewCount = tuple.getScore();
                    Long rank = redisTemplate.opsForZSet().reverseRank(key, tuple.getValue());

                    String productName = productRepository.findById(productId)
                            .map(ProductEntity::getName)
                            .orElse("Unknown Product");

                    return new ProductRankingDto(
                            productId,
                            productName,
                            viewCount,
                            rank != null ? rank + 1 : null
                    );
                })
                .toList();
    }

    public ProductRankingDto getProductRanking(Long productId) {
        String key = getTodayRankingKey();
        log.debug("Getting ranking for product: id={}, key={}", productId, key);

        Double viewCount = redisTemplate.opsForZSet().score(key, productId.toString());
        Long rank = redisTemplate.opsForZSet().reverseRank(key, productId.toString());

        String productName = productRepository.findById(productId)
                .map(ProductEntity::getName)
                .orElse("Unknown Product");

        return new ProductRankingDto(
                productId,
                productName,
                viewCount != null ? viewCount : 0.0,
                rank != null ? rank + 1 : null
        );
    }

    private String getTodayRankingKey() {
        String today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        return RANKING_KEY_PREFIX + today;
    }
}
