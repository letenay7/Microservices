package org.example.product.service;
import org.example.product.dto.ProductResponseDTO;
import org.example.product.dto.ProductUpdateDTO;
import org.example.product.entity.Product;
import org.example.product.dto.ProductRequestDTO;
import org.example.product.exception.InvalidQuantityException;
import org.example.product.exception.ProductConflictException;
import org.example.product.exception.ProductServiceException;
import org.example.product.exception.ProductVersionException;
import org.example.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Cacheable(value = "products", key = "#id")
    public Product findById(Long id) {
        return productRepository.findById(id).orElseThrow(() ->
                new ProductServiceException("Product with id " + id +" not found"));
    }

    @Transactional
    public ProductResponseDTO saveProduct(ProductRequestDTO request, String createdBy) {
        Product product = Product.builder()
                .name(request.name())
                .description(request.description())
                .price(request.price())
                .quantity(request.quantity())
                .createdBy(createdBy)
                .build();
        Product savedProduct = productRepository.save(product);
        return mapToResponse(savedProduct);
    }

    @CacheEvict(value = "products", key = "#id")
    @Transactional
    public ProductUpdateDTO updateProduct(Long id, ProductRequestDTO request,
                                            String createdBy, String ifMatch) {
        Product toUpdate = findById(id);
        if (!("\"" + toUpdate.getVersion() + "\"").equals(ifMatch)) {
            throw new ProductVersionException("Product version not match", null);
        }

        toUpdate.setName(request.name());
        toUpdate.setDescription(request.description());
        toUpdate.setPrice(request.price());
        if (request.quantity() < 0) {
            throw new InvalidQuantityException("Quantity update cannot be less than 0");
        }
        toUpdate.setQuantity(request.quantity());
        toUpdate.setCreatedBy(createdBy);
        Product updated;
        try {
            updated = productRepository.saveAndFlush(toUpdate);
        } catch (OptimisticLockingFailureException ex) {
            throw new ProductVersionException(
                    "Product changed during the update; reload and retry", ex);
        }
        return new ProductUpdateDTO(mapToResponse(updated), updated.getVersion());
    }

    @Transactional
    @CacheEvict(value = "products", key = "#id")
    public ProductUpdateDTO updateProductQuantity(Long id, ProductRequestDTO request, String updatedBy) {
        if (request.quantity() < 0) {
            throw new InvalidQuantityException("Quantity update cannot be less than 0");
        }
        int updatedCount = productRepository.addQuantity(
                id, request.name(), request.quantity(), updatedBy, Integer.MAX_VALUE);
        if (updatedCount == 0) {
            Product product = productRepository.findById(id).orElseThrow(() ->
                    new ProductServiceException("Product with id " + id + " not found"));
            if (!product.getName().equalsIgnoreCase(request.name())) {
                throw new ProductConflictException("Product names do not match");
            }
            throw new ProductConflictException("Quantity exceeds limit");
        }

        Product updated = productRepository.findById(id).orElseThrow(() ->
                new ProductServiceException("Product with id " + id + " not found"));
        return new ProductUpdateDTO(mapToResponse(updated), updated.getVersion());
    }

    @CacheEvict(value = "products", key = "#id")
    @Transactional
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductServiceException("Product with id" + id + " not found");
        }
        productRepository.deleteById(id);
    }

    public List<ProductResponseDTO> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private ProductResponseDTO mapToResponse(Product product) {
        return new ProductResponseDTO(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getQuantity(),
                System.currentTimeMillis()
                );
    }
}
