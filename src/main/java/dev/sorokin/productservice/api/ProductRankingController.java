package dev.sorokin.productservice.api;

import dev.sorokin.productservice.domain.service.ProductRankingService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


import java.util.List;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/product-rankings")
@RequiredArgsConstructor
public class ProductRankingController {

    private final ProductRankingService productRankingService;

    @PostMapping("/views/{productId}")
    public ResponseEntity<Void> recordProductView(@PathVariable @Positive Long productId) {
        log.info("Recording view for product: {}", productId);
        productRankingService.recordProductView(productId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/top")
    public ResponseEntity<List<ProductRankingDto>> getTopRatedProducts(@RequestParam(value = "limit", defaultValue = "10") @Positive int limit) {
        log.info("Getting top {} trending products", limit);
        List<ProductRankingDto> rankings = productRankingService.getTopRatedProducts(limit);
        return ResponseEntity.ok(rankings);
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<ProductRankingDto> getProductRanking(@PathVariable @Positive Long productId) {
        log.info("Getting ranking for product: {}", productId);
        ProductRankingDto ranking = productRankingService.getProductRanking(productId);
        return ResponseEntity.ok(ranking);
    }
}
