package org.example.product.service;

import org.example.product.dto.ProductRequestDTO;
import org.example.product.dto.ProductResponseDTO;
import org.example.product.dto.ProductUpdateDTO;
import org.example.product.entity.Product;
import org.example.product.exception.ProductConflictException;
import org.example.product.exception.InvalidQuantityException;
import org.example.product.exception.ProductServiceException;
import org.example.product.exception.ProductVersionException;
import org.example.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTests {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void findById_shouldReturnProductWhenFound() {
        Product product = product(1L, "Keyboard", 10);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        Product result = productService.findById(1L);

        assertSame(product, result);
    }

    @Test
    void findById_shouldThrowWhenProductDoesNotExist() {
        when(productRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ProductServiceException.class, () -> productService.findById(1L));
    }

    @Test
    void saveProduct_shouldBuildProductAndReturnResponse() {
        ProductRequestDTO request = request("Keyboard", "Mechanical", "89.99", 10);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        long startTime = System.currentTimeMillis();
        ProductResponseDTO result = productService.saveProduct(request, "alice");
        long endTime = System.currentTimeMillis();

        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(productCaptor.capture());
        Product saved = productCaptor.getValue();
        assertEquals("Keyboard", saved.getName());
        assertEquals("Mechanical", saved.getDescription());
        assertEquals(new BigDecimal("89.99"), saved.getPrice());
        assertEquals(10, saved.getQuantity());
        assertEquals("alice", saved.getCreatedBy());
        assertEquals(1L, result.id());
        assertEquals("Keyboard", result.name());
        assertEquals(new BigDecimal("89.99"), result.price());
        assertEquals(10, result.quantity());
        assertTrue(result.timestamp() >= startTime && result.timestamp() <= endTime);
    }

    @Test
    void updateProduct_shouldUpdateProductAndReturnResponse() {
        Product existing = product(1L, "Old name", 2);
        ProductRequestDTO request = request("New name", "Updated description", "25.50", 7);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> {
            Product updated = invocation.getArgument(0);
            updated.setVersion(updated.getVersion() + 1);
            return updated;
        });

        ProductUpdateDTO result = productService.updateProduct(1L, request, "bob", "\"0\"");

        assertEquals("New name", existing.getName());
        assertEquals("Updated description", existing.getDescription());
        assertEquals(new BigDecimal("25.50"), existing.getPrice());
        assertEquals(7, existing.getQuantity());
        assertEquals("bob", existing.getCreatedBy());
        assertEquals(1L, result.response().id());
        assertEquals("New name", result.response().name());
        assertEquals(1L, result.version());
        verify(productRepository).saveAndFlush(existing);
    }

    @Test
    void updateProduct_shouldThrowWhenProductDoesNotExist() {
        when(productRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ProductServiceException.class,
                () -> productService.updateProduct(
                        1L, request("Keyboard", "Mechanical", "89.99", 10), "alice", "\"0\""));

        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void updateProduct_shouldRejectStaleIfMatchVersion() {
        Product existing = product(1L, "Keyboard", 10);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(ProductVersionException.class,
                () -> productService.updateProduct(1L, request("Keyboard", "Mechanical", "89.99", 20),
                        "alice", "\"1\""));

        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void updateProduct_shouldTranslateOptimisticLockFailureToVersionException() {
        Product existing = product(1L, "Keyboard", 10);
        ProductRequestDTO request = request("Keyboard", "Mechanical", "89.99", 20);
        ObjectOptimisticLockingFailureException optimisticLockFailure =
                new ObjectOptimisticLockingFailureException(Product.class, 1L);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.saveAndFlush(existing)).thenThrow(optimisticLockFailure);

        ProductVersionException exception = assertThrows(ProductVersionException.class,
                () -> productService.updateProduct(1L, request, "alice", "\"0\""));

        assertEquals(optimisticLockFailure, exception.getCause());
        verify(productRepository).saveAndFlush(existing);
    }

    @Test
    void updateProduct_shouldRejectNegativeQuantity() {
        Product existing = product(1L, "Keyboard", 10);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(InvalidQuantityException.class,
                () -> productService.updateProduct(
                        1L, request("Keyboard", "Mechanical", "89.99", -3), "alice", "\"0\""));

        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void updateProductQuantity_shouldAddQuantityWhenNamesMatchIgnoringCase() {
        ProductRequestDTO request = request("KEYBOARD", "", "0.00", 3);
        Product updated = product(1L, "Keyboard", 7);
        when(productRepository.addQuantity(1L, "KEYBOARD", 3, "bob", Integer.MAX_VALUE)).thenReturn(1);
        when(productRepository.findById(1L)).thenReturn(Optional.of(updated));

        ProductUpdateDTO result = productService.updateProductQuantity(1L, request, "bob");

        assertEquals(7, result.response().quantity());
        verify(productRepository).addQuantity(1L, "KEYBOARD", 3, "bob", Integer.MAX_VALUE);
        verify(productRepository).findById(1L);
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void updateProductQuantity_shouldRejectNegativeQuantityBeforeRepositoryUpdate() {
        ProductRequestDTO request = request("Keyboard", "Mechanical", "89.99", -3);

        assertThrows(InvalidQuantityException.class,
                () -> productService.updateProductQuantity(1L, request, "alice"));

        verify(productRepository, never())
                .addQuantity(1L, "Keyboard", -3, "alice", Integer.MAX_VALUE);
    }

    @Test
    void updateProductQuantity_shouldThrowWhenNamesDoNotMatch() {
        Product existing = product(1L, "Keyboard", 4);
        ProductRequestDTO request = request("Mouse", "", "0.00", 3);
        when(productRepository.addQuantity(1L, "Mouse", 3, "bob", Integer.MAX_VALUE)).thenReturn(0);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(ProductConflictException.class,
                () -> productService.updateProductQuantity(1L, request, "bob"));

        assertEquals(4, existing.getQuantity());
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void updateProductQuantity_shouldThrowWhenProductDoesNotExist() {
        ProductRequestDTO request = request("Keyboard", "", "0.00", 3);
        when(productRepository.addQuantity(1L, "Keyboard", 3, "bob", Integer.MAX_VALUE)).thenReturn(0);
        when(productRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ProductServiceException.class,
                () -> productService.updateProductQuantity(1L, request, "bob"));
    }

    @Test
    void updateProductQuantity_shouldThrowWhenQuantityWouldOverflow() {
        Product existing = product(1L, "Keyboard", Integer.MAX_VALUE);
        ProductRequestDTO request = request("Keyboard", "", "0.00", 1);
        when(productRepository.addQuantity(1L, "Keyboard", 1, "bob", Integer.MAX_VALUE)).thenReturn(0);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThrows(ProductConflictException.class,
                () -> productService.updateProductQuantity(1L, request, "bob"));
    }

    @Test
    void deleteProduct_shouldDeleteExistingProduct() {
        when(productRepository.existsById(1L)).thenReturn(true);

        productService.deleteProduct(1L);

        verify(productRepository).deleteById(1L);
    }

    @Test
    void deleteProduct_shouldThrowWhenProductDoesNotExist() {
        when(productRepository.existsById(1L)).thenReturn(false);

        assertThrows(ProductServiceException.class, () -> productService.deleteProduct(1L));

        verify(productRepository, never()).deleteById(1L);
    }

    @Test
    void getAllProducts_shouldReturnProductsFromRepository() {
        List<Product> products = List.of(product(1L, "Keyboard", 10), product(2L, "Mouse", 5));
        when(productRepository.findAll()).thenReturn(products);

        List<ProductResponseDTO> result = productService.getAllProducts();

        assertEquals(2, result.size());
        assertEquals(1L, result.getFirst().id());
        assertEquals("Keyboard", result.getFirst().name());
        assertEquals(new BigDecimal("10.00"), result.get(0).price());
        assertEquals(10, result.get(0).quantity());
        assertEquals(2L, result.get(1).id());
        assertEquals("Mouse", result.get(1).name());
        assertEquals(new BigDecimal("10.00"), result.get(1).price());
        assertEquals(5, result.get(1).quantity());
    }

    private static Product product(Long id, String name, int quantity) {
        return Product.builder()
                .id(id)
                .name(name)
                .description(name + " description")
                .price(new BigDecimal("10.00"))
                .quantity(quantity)
                .version(0L)
                .createdBy("alice")
                .build();
    }

    private static ProductRequestDTO request(String name, String description, String price, int quantity) {
        return new ProductRequestDTO(name, description, new BigDecimal(price), quantity);
    }

}