package org.example.product.controller;

import jakarta.validation.Valid;
import org.example.product.dto.ProductResponseDTO;
import org.example.product.entity.Product;
import org.example.product.dto.ProductRequestDTO;
import org.example.product.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts(
            @RequestHeader(value = "X-Auth-Username", defaultValue = "empty") String username) {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> getProductById(@PathVariable Long id,
                                                  @RequestHeader(
                                                          value = "X-Auth-Username",
                                                          defaultValue = "empty") String username) {
        Product product = productService.findById(id);
        return ResponseEntity.ok(
                new ProductResponseDTO(
                        product.getId(),
                        product.getName(),
                        product.getPrice(),
                        product.getQuantity(),
                        System.currentTimeMillis()
        ));
    }

    @PostMapping
    public ResponseEntity<ProductResponseDTO> createProduct(@RequestBody @Valid ProductRequestDTO request,
                                                            @RequestHeader("X-Auth-Username") String username) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.saveProduct(request, username));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProductById(@PathVariable Long id,
                                                  @RequestHeader(value = "X-Auth-Username",
                                                          defaultValue = "empty") String username) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> updateProductById(@PathVariable Long id,
                                                     @RequestBody @Valid ProductRequestDTO request,
                                                     @RequestHeader("X-Auth-Username") String username) {
        ProductResponseDTO updatedProduct = productService.updateProduct(id, request, username);
        return ResponseEntity.ok(updatedProduct);
    }

    @PutMapping("update-quantity/{id}")
    public ResponseEntity<ProductResponseDTO> updateProductQuantity(@PathVariable Long id,
                                                         @RequestBody @Valid ProductRequestDTO request,
                                                         @RequestHeader("X-Auth-Username") String username) {
        Product toUpdate = productService.findById(id);
        ProductResponseDTO updated = productService.updateProductQuantity(toUpdate, request, username);
        return ResponseEntity.ok(updated);
    }
}
