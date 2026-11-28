package org.example.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProductResponseDTO(long id,
                                 @NotBlank String name,
                                 @NotNull @Min(0) BigDecimal price,
                                 @NotNull @Min(0) Integer quantity,
                                 @NotNull long timestamp) {
}
