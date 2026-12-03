package org.example.product.exception;

public class ProductVersionException extends RuntimeException {
    public ProductVersionException(String message,  Throwable cause) {
        super(message, cause);
    }
}
