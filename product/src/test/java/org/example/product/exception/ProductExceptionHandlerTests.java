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
}