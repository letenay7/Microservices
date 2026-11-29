package org.example.product.dto;

import java.math.BigDecimal;

public record ProductResponseDTO(long id,
                                 String name,
                                 BigDecimal price,
                                 Integer quantity,
                                 long timestamp) {
}
