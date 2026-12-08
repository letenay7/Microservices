package org.example.product.repository;

import jakarta.persistence.EntityManager;
import org.example.product.entity.Product;
import org.example.product.support.TestContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Import(TestContainerConfig.class)
class ProductRepositoryPersistenceTests {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        entityManager.clear();
    }

    @Test
    void shouldPersistAndReloadProduct() {
        Product savedProduct = productRepository.saveAndFlush(createProduct());
        entityManager.clear();

        Product reloadedProduct = productRepository.findById(savedProduct.getId()).orElseThrow();

        assertNotNull(reloadedProduct.getId());
        assertEquals("Desk Chair", reloadedProduct.getName());
        assertEquals("Ergonomic office chair", reloadedProduct.getDescription());
        assertEquals(new BigDecimal("149.99"), reloadedProduct.getPrice());
        assertEquals(12, reloadedProduct.getQuantity());
        assertEquals("test-user", reloadedProduct.getCreatedBy());
    }

    @Test
    void shouldPersistProductUpdates() {
        Product savedProduct = productRepository.saveAndFlush(createProduct());
        entityManager.clear();
        Product productToUpdate = productRepository.findById(savedProduct.getId()).orElseThrow();
        productToUpdate.setPrice(new BigDecimal("129.99"));
        productToUpdate.setQuantity(8);

        productRepository.saveAndFlush(productToUpdate);
        entityManager.clear();

        Product updatedProduct = productRepository.findById(savedProduct.getId()).orElseThrow();

        assertEquals(new BigDecimal("129.99"), updatedProduct.getPrice());
        assertEquals(8, updatedProduct.getQuantity());
    }

    @Test
    void shouldDeletePersistedProduct() {
        Product savedProduct = productRepository.saveAndFlush(createProduct());

        productRepository.deleteById(savedProduct.getId());
        productRepository.flush();

        assertFalse(productRepository.existsById(savedProduct.getId()));
    }

    private Product createProduct() {
        return Product.builder()
                .name("Desk Chair")
                .description("Ergonomic office chair")
                .price(new BigDecimal("149.99"))
                .quantity(12)
                .createdBy("test-user")
                .build();
    }
}