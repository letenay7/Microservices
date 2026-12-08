package org.example.product.service;

import org.example.product.dto.ProductRequestDTO;
import org.example.product.entity.Product;
import org.example.product.repository.ProductRepository;
import org.example.product.support.TestContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(TestContainerConfig.class)
class ProductCacheIntegrationTests {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Cache productsCache;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        productsCache = cacheManager.getCache("products");
        assertNotNull(productsCache);
        productsCache.clear();
    }

    @Test
    void quantityUpdate_shouldEvictStaleEntryAfterCommit() {
        Product product = createProduct(10);
        productService.findById(product.getId());
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                productService.updateProductQuantity(product.getId(), quantityRequest(3), "cache-test");

                Future<Product> concurrentRead = executor.submit(() -> productService.findById(product.getId()));
                try {
                    assertEquals(10, concurrentRead.get(5, TimeUnit.SECONDS).getQuantity());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                } catch (ExecutionException | TimeoutException ex) {
                    throw new AssertionError(ex);
                }
            });
        } finally {
            executor.shutdownNow();
        }

        assertNull(productsCache.get(product.getId()));
        assertEquals(13, productService.findById(product.getId()).getQuantity());
    }

    @Test
    void quantityUpdate_shouldKeepCachedEntryWhenTransactionRollsBack() {
        Product product = createProduct(20);
        productService.findById(product.getId());

        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    productService.updateProductQuantity(product.getId(), quantityRequest(5), "cache-test");
                    throw new IllegalStateException("rollback test transaction");
                }));

        assertNotNull(productsCache.get(product.getId()));
        assertEquals(20, productRepository.findById(product.getId()).orElseThrow().getQuantity());
        assertEquals(20, productService.findById(product.getId()).getQuantity());
    }

    private Product createProduct(int quantity) {
        return productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(quantity)
                .createdBy("cache-test")
                .build());
    }

    private ProductRequestDTO quantityRequest(int quantity) {
        return new ProductRequestDTO("Keyboard", "Mechanical", BigDecimal.ZERO, quantity);
    }
}