package dev.sorokin.productservice.domain.service;

import dev.sorokin.productservice.api.ProductRankingDto;
import dev.sorokin.productservice.domain.db.ProductEntity;
import dev.sorokin.productservice.domain.db.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class ProductRankingServiceIntegrationTest {

    private static final int REDIS_PORT = 6379;

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(REDIS_PORT);

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:15-alpine"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(REDIS_PORT));
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private ProductRankingService productRankingService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private ProductEntity product1;
    private ProductEntity product2;
    private ProductEntity product3;

    @BeforeEach
    void setUp() {
        String todayKey = "ranking:views:" + LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        redisTemplate.delete(todayKey);

        productRepository.deleteAll();

        product1 = productRepository.save(ProductEntity.builder()
                .name("Ski Lesson")
                .price(BigDecimal.valueOf(100))
                .description("Beginner ski lesson")
                .build());

        product2 = productRepository.save(ProductEntity.builder()
                .name("Snowboard Lesson")
                .price(BigDecimal.valueOf(120))
                .description("Beginner snowboard lesson")
                .build());

        product3 = productRepository.save(ProductEntity.builder()
                .name("Mountain Guide Tour")
                .price(BigDecimal.valueOf(200))
                .description("Guided mountain tour")
                .build());
    }

    @Test
    void recordProductViewShouldIncrementViewCount() {
        productRankingService.recordProductView(product1.getId());
        productRankingService.recordProductView(product1.getId());
        productRankingService.recordProductView(product1.getId());

        ProductRankingDto ranking = productRankingService.getProductRanking(product1.getId());

        assertThat(ranking.viewCount()).isEqualTo(3.0);
    }

    @Test
    void recordProductViewShouldTrackMultipleProducts() {
        productRankingService.recordProductView(product1.getId());
        productRankingService.recordProductView(product2.getId());
        productRankingService.recordProductView(product2.getId());

        ProductRankingDto ranking1 = productRankingService.getProductRanking(product1.getId());
        ProductRankingDto ranking2 = productRankingService.getProductRanking(product2.getId());

        assertThat(ranking1.viewCount()).isEqualTo(1.0);
        assertThat(ranking2.viewCount()).isEqualTo(2.0);
    }

    @Test
    void getTopRatedProductsShouldReturnProductsOrderedByViews() {
        for (int i = 0; i < 5; i++) {
            productRankingService.recordProductView(product3.getId());
        }
        for (int i = 0; i < 3; i++) {
            productRankingService.recordProductView(product1.getId());
        }
        productRankingService.recordProductView(product2.getId());

        List<ProductRankingDto> topProducts = productRankingService.getTopRatedProducts(10);

        assertThat(topProducts).hasSize(3);
        assertThat(topProducts.get(0).productId()).isEqualTo(product3.getId());
        assertThat(topProducts.get(0).productName()).isEqualTo("Mountain Guide Tour");
        assertThat(topProducts.get(0).viewCount()).isEqualTo(5.0);
        assertThat(topProducts.get(0).rank()).isEqualTo(1L);

        assertThat(topProducts.get(1).productId()).isEqualTo(product1.getId());
        assertThat(topProducts.get(1).productName()).isEqualTo("Ski Lesson");
        assertThat(topProducts.get(1).viewCount()).isEqualTo(3.0);
        assertThat(topProducts.get(1).rank()).isEqualTo(2L);

        assertThat(topProducts.get(2).productId()).isEqualTo(product2.getId());
        assertThat(topProducts.get(2).productName()).isEqualTo("Snowboard Lesson");
        assertThat(topProducts.get(2).viewCount()).isEqualTo(1.0);
        assertThat(topProducts.get(2).rank()).isEqualTo(3L);
    }

    @Test
    void getTopRatedProductsShouldRespectLimit() {
        productRankingService.recordProductView(product1.getId());
        productRankingService.recordProductView(product2.getId());
        productRankingService.recordProductView(product3.getId());

        List<ProductRankingDto> topProducts = productRankingService.getTopRatedProducts(2);

        assertThat(topProducts).hasSize(2);
    }

    @Test
    void getTopRatedProductsShouldReturnEmptyListWhenNoViews() {
        List<ProductRankingDto> topProducts = productRankingService.getTopRatedProducts(10);

        assertThat(topProducts).isEmpty();
    }

    @Test
    void getProductRankingShouldReturnCorrectRank() {
        for (int i = 0; i < 10; i++) {
            productRankingService.recordProductView(product2.getId());
        }
        for (int i = 0; i < 5; i++) {
            productRankingService.recordProductView(product1.getId());
        }
        productRankingService.recordProductView(product3.getId());

        ProductRankingDto ranking1 = productRankingService.getProductRanking(product1.getId());
        ProductRankingDto ranking2 = productRankingService.getProductRanking(product2.getId());
        ProductRankingDto ranking3 = productRankingService.getProductRanking(product3.getId());

        assertThat(ranking2.rank()).isEqualTo(1L);
        assertThat(ranking1.rank()).isEqualTo(2L);
        assertThat(ranking3.rank()).isEqualTo(3L);
    }

    @Test
    void getProductRankingShouldReturnZeroViewsForUnviewedProduct() {
        ProductRankingDto ranking = productRankingService.getProductRanking(product1.getId());

        assertThat(ranking.viewCount()).isEqualTo(0.0);
        assertThat(ranking.rank()).isNull();
    }

    @Test
    void getProductRankingShouldReturnUnknownProductForDeletedProduct() {
        Long deletedProductId = 99999L;

        productRankingService.recordProductView(deletedProductId);

        ProductRankingDto ranking = productRankingService.getProductRanking(deletedProductId);

        assertThat(ranking.productName()).isEqualTo("Unknown Product");
        assertThat(ranking.viewCount()).isEqualTo(1.0);
    }

    @Test
    void getProductRankingShouldIncludeProductName() {
        productRankingService.recordProductView(product1.getId());

        ProductRankingDto ranking = productRankingService.getProductRanking(product1.getId());

        assertThat(ranking.productId()).isEqualTo(product1.getId());
        assertThat(ranking.productName()).isEqualTo("Ski Lesson");
    }
}
