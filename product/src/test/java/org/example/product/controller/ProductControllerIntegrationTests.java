package org.example.product.controller;

import jakarta.validation.ConstraintViolationException;
import org.example.product.dto.ProductRequestDTO;
import org.example.product.dto.ProductUpdateDTO;
import org.example.product.entity.Product;
import org.example.product.repository.ProductRepository;
import org.example.product.service.ProductService;
import org.example.product.support.TestContainerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestContainerConfig.class)
class ProductControllerIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private ObjectMapper objectMapper;
    private static String USER_ID;

    private String generateRandomUUID() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        USER_ID = generateRandomUUID();
    }

    @Test
    @DisplayName("POST /api/products - Should create a product and save to Postgres")
    void shouldCreateProduct() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Gaming Laptop",
                "High performance laptop",
                new BigDecimal("1299.99"),
                5
        );

        mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Gaming Laptop"))
                .andExpect(jsonPath("$.price").value(1299.99))
                .andExpect(jsonPath("$.quantity").value(5));
    }

    @Test
    @DisplayName("Persistence should reject a product with negative quantity")
    void shouldRejectNegativeQuantityWhenPersistingProduct() {
        Product product = Product.builder()
                .name("Gaming Laptop")
                .description("High performance laptop")
                .price(new BigDecimal("1299.99"))
                .quantity(-1)
                .createdBy(USER_ID)
                .build();

        assertThrows(ConstraintViolationException.class, () -> productRepository.saveAndFlush(product));
    }

    @Test
    @DisplayName("Persistence should reject a product with negative price")
    void shouldRejectNegativePriceWhenPersistingProduct() {
        Product product = Product.builder()
                .name("Gaming Laptop")
                .description("High performance laptop")
                .price(new BigDecimal("-0.01"))
                .quantity(5)
                .createdBy(USER_ID)
                .build();

        assertThrows(ConstraintViolationException.class, () -> productRepository.saveAndFlush(product));
    }

    @Test
    @DisplayName("GET /api/products - Should return all created products")
    void shouldGetAllProducts() throws Exception {
        ProductRequestDTO product1 = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("89.99"), 20);
        ProductRequestDTO product2 = new ProductRequestDTO(
                "Mouse", "Wireless", new BigDecimal("49.99"), 15);



        mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username",USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(product1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(product2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Keyboard"))
                .andExpect(jsonPath("$[1].name").value("Mouse"));
    }

    @Test
    @DisplayName("GET /api/products/{id} - Should fetch single product (and cache it)")
    void shouldGetProductById() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "4K Monitor", "32-inch UHD", new BigDecimal("450.00"), 8);

        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long productId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.name").value("4K Monitor"));

        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Get - wrong id")
    void shouldNotGetProductById() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "4K Monitor", "32-inch UHD", new BigDecimal("450.00"), 8);

        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long productId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/products/" + -productId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

    }

    @Test
    @DisplayName("DELETE /api/products/{id} - Should delete product from DB and evict cache")
    void shouldDeleteProduct() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Temporary Item", "To be deleted", new BigDecimal("10.00"), 1);

        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long productId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(delete("/api/products/" + productId))
                .andExpect(status().isNoContent());

        assertFalse(productRepository.existsById(productId));
    }
    @Test
    @DisplayName("DELETE /api/products/{id} - Should return 404 when product to delete does not exist")
    void shouldNotDeleteNonExistentProduct() throws Exception {
        mockMvc.perform(delete("/api/products/" + -99900L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("PUT /api/products/{id} - Should return 404 when product to update does not exist")
    void shouldNotUpdateNonExistentProduct() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Non-existent", "Ghost item", new BigDecimal("99.99"), 5);

        mockMvc.perform(put("/api/products/" + -999L)
                        .header("X-Auth-Username", USER_ID)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("PUT /api/products/update-quantity/{id} - Should return 404 when product for quantity update does not exist")
    void shouldNotUpdateQuantityNonExistentProduct() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Non-existent", "Ghost item", new BigDecimal("99.99"), 10);

        mockMvc.perform(put("/api/products/update-quantity/" + -999L)
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
    @Test
    @DisplayName("PUT should update product")
    void shouldUpdateProduct() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("89.99"), 20);
        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long productId = objectMapper.readTree(response).get("id").asLong();
        String etag = mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        ProductRequestDTO request2 = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("69.99"), 20);
        mockMvc.perform(put("/api/products/" + productId)
                        .header("X-Auth-Username", USER_ID)
                        .header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.price").value(69.99));
    }

    @Test
    @DisplayName("PUT Should update product quantity")
    void shouldUpdateProductQuantity() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Mouse", "Mechanical", new BigDecimal("89.99"), 20);

        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long productId = objectMapper.readTree(response).get("id").asLong();

        ProductRequestDTO request2 = new ProductRequestDTO(
                "Mouse", "Mechanical", new BigDecimal("89.99"), 5);

        mockMvc.perform(put("/api/products/update-quantity/" + productId)
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(25));
    }

    @Test
    @DisplayName("Quantity update should return an ETag usable for a full update")
    void quantityUpdate_shouldReturnEtagForSubsequentFullUpdate() throws Exception {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());

        mockMvc.perform(get("/api/products/" + product.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""));

        ProductRequestDTO quantityRequest = new ProductRequestDTO(
                "Keyboard", "Mechanical", BigDecimal.ZERO, 3);
        String updatedEtag = mockMvc.perform(put("/api/products/update-quantity/" + product.getId())
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quantityRequest)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.quantity").value(13))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        ProductRequestDTO fullUpdateRequest = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("99.99"), 13);
        mockMvc.perform(put("/api/products/" + product.getId())
                        .header("X-Auth-Username", USER_ID)
                        .header(HttpHeaders.IF_MATCH, updatedEtag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fullUpdateRequest)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"2\""))
                .andExpect(jsonPath("$.price").value(99.99))
                .andExpect(jsonPath("$.quantity").value(13));
    }

    @Test
    @DisplayName("Negative quantity increments should be rejected at the HTTP boundary")
    void negativeQuantityIncrement_shouldReturnBadRequest() throws Exception {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());
        ProductRequestDTO request = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("89.99"), -3);

        mockMvc.perform(put("/api/products/update-quantity/" + product.getId())
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        assertEquals(10, productRepository.findById(product.getId()).orElseThrow().getQuantity());
    }

    @Test
    @Transactional
    @DisplayName("Repository should not decrement quantity for a negative increment")
    void repositoryShouldRejectNegativeQuantityIncrement() {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());

        int updatedRows = productRepository.addQuantity(
                product.getId(), "Keyboard", -3, USER_ID, Integer.MAX_VALUE);

        assertEquals(0, updatedRows);
        assertEquals(10, productRepository.findById(product.getId()).orElseThrow().getQuantity());
    }

    @Test
    @DisplayName("Concurrent quantity updates should both be applied")
    void concurrentQuantityUpdates_shouldApplyBothIncrements() throws Exception {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());
        productService.findById(product.getId());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<ProductUpdateDTO> addThree = executor.submit(() -> {
                start.await();
                return productService.updateProductQuantity(
                        product.getId(), new ProductRequestDTO("Keyboard", "Mechanical", BigDecimal.ZERO, 3), USER_ID);
            });
            Future<ProductUpdateDTO> addFive = executor.submit(() -> {
                start.await();
                return productService.updateProductQuantity(
                        product.getId(), new ProductRequestDTO("Keyboard", "Mechanical", BigDecimal.ZERO, 5), USER_ID);
            });
            start.countDown();

            addThree.get(10, TimeUnit.SECONDS);
            addFive.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(18, productRepository.findById(product.getId()).orElseThrow().getQuantity());
    }

    @Test
    @DisplayName("A stale full update should not overwrite a concurrent quantity increment")
    void staleFullUpdate_shouldFailAfterQuantityIncrement() {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());
        Product staleProduct = productRepository.findById(product.getId()).orElseThrow();

        productService.updateProductQuantity(product.getId(),
                new ProductRequestDTO("Keyboard", "Mechanical", BigDecimal.ZERO, 3), USER_ID);
        staleProduct.setQuantity(20);

        assertThrows(OptimisticLockingFailureException.class, () -> productRepository.saveAndFlush(staleProduct));

        assertEquals(13, productRepository.findById(product.getId()).orElseThrow().getQuantity());
    }

    @Test
    @DisplayName("A stale If-Match value should reject a full update after a quantity increment")
    void staleIfMatch_shouldRejectFullUpdateAfterQuantityIncrement() throws Exception {
        Product product = productRepository.save(Product.builder()
                .name("Keyboard")
                .description("Mechanical")
                .price(new BigDecimal("89.99"))
                .quantity(10)
                .createdBy(USER_ID)
                .build());
        String etag = mockMvc.perform(get("/api/products/" + product.getId()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        productService.updateProductQuantity(product.getId(),
                new ProductRequestDTO("Keyboard", "Mechanical", BigDecimal.ZERO, 3), USER_ID);

        ProductRequestDTO staleUpdate = new ProductRequestDTO(
                "Keyboard", "Mechanical", new BigDecimal("89.99"), 20);
        mockMvc.perform(put("/api/products/" + product.getId())
                        .header("X-Auth-Username", USER_ID)
                        .header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleUpdate)))
                .andExpect(status().isPreconditionFailed());

        assertEquals(13, productRepository.findById(product.getId()).orElseThrow().getQuantity());
    }

    @Test
    @DisplayName("PUT /api/products/update-quantity/{id} - Should fail or handle mismatch when product names don't match")
    void shouldNotUpdateQuantityWhenNamesDoNotMatch() throws Exception {
        ProductRequestDTO request = new ProductRequestDTO(
                "Original Mouse", "Mechanical", new BigDecimal("89.99"), 20);

        String response = mockMvc.perform(post("/api/products")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long productId = objectMapper.readTree(response).get("id").asLong();

        ProductRequestDTO request2 = new ProductRequestDTO(
                "Completely Different Name", "Mechanical", new BigDecimal("89.99"), 5);

        mockMvc.perform(put("/api/products/update-quantity/" + productId)
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isConflict());
    }
}