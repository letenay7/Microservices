package org.example.product.exception;

import org.example.product.dto.ProductErrorDTO;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class ProductExceptionHandler {

    @ExceptionHandler(ProductServiceException.class)
    public ResponseEntity<ProductErrorDTO> handleProductServiceException(ProductServiceException ex) {
        ProductErrorDTO errorDTO = new ProductErrorDTO(
                HttpStatus.NOT_FOUND.value(), ex.getMessage(), System.currentTimeMillis());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorDTO);
    }

    @ExceptionHandler(ProductConflictException.class)
    public ResponseEntity<ProductErrorDTO> handleProductConflictException(ProductConflictException ex) {
        ProductErrorDTO errorDTO = new ProductErrorDTO(
                HttpStatus.CONFLICT.value(), ex.getMessage(), System.currentTimeMillis());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorDTO);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProductErrorDTO> handleOptimisticLockingFailure(OptimisticLockingFailureException ex) {
        ProductErrorDTO errorDTO = new ProductErrorDTO(
                HttpStatus.CONFLICT.value(), "Product was modified by another request; " +
                "reload and retry",
                System.currentTimeMillis());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorDTO);
    }

    @ExceptionHandler(ProductVersionException.class)
    public ResponseEntity<ProductErrorDTO> handleProductVersionException(ProductVersionException ex) {
        ProductErrorDTO errorDTO = new ProductErrorDTO(
                HttpStatus.PRECONDITION_FAILED.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.PRECONDITION_FAILED).body(errorDTO);
    }

    @ExceptionHandler(InvalidQuantityException.class)
    public ResponseEntity<ProductErrorDTO> handleInvalidQuantityException(InvalidQuantityException ex) {
        ProductErrorDTO errorDTO = new ProductErrorDTO(
                HttpStatus.BAD_REQUEST.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorDTO);
    }
}
