package org.example.product.exception;

import org.example.product.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductExceptionHandlerTests {

    @Test
    void handleOptimisticLockingFailure_shouldReturnConflict() {
        ProductExceptionHandler exceptionHandler = new ProductExceptionHandler();
        ObjectOptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(Product.class, 1L);

        var response = exceptionHandler.handleOptimisticLockingFailure(exception);

        assertEquals(HttpStatus.CONFLICT.value(), response.getStatusCode().value());
    }

    @Test
    void handleProductVersionException_shouldReturnPreconditionFailed() {
        ProductExceptionHandler exceptionHandler = new ProductExceptionHandler();

        var response = exceptionHandler.handleProductVersionException(
                new ProductVersionException("Product changed during the update", null));

        assertEquals(HttpStatus.PRECONDITION_FAILED.value(), response.getStatusCode().value());
    }

    @Test
    void handleInvalidQuantityException_shouldReturnBadRequest() {
        ProductExceptionHandler exceptionHandler = new ProductExceptionHandler();

        var response = exceptionHandler.handleInvalidQuantityException(
                new InvalidQuantityException("Quantity must not be negative"));

        assertEquals(HttpStatus.BAD_REQUEST.value(), response.getStatusCode().value());
    }
}