package org.example.order.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OrderItemDTOValidationTests {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(OrderItemDTO item) {
        return validator.validate(item).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validItemShouldHaveNoViolations() {
        OrderItemDTO item = new OrderItemDTO(1L, 2);

        assertThat(violatedFields(item)).isEmpty();
    }

    @Test
    void nullRequiredFieldsShouldBeRejected() {
        OrderItemDTO item = new OrderItemDTO(null, null);

        assertThat(violatedFields(item)).containsExactlyInAnyOrder("productId", "quantity");
    }

    @Test
    void nonPositiveProductIdShouldBeRejected() {
        assertThat(violatedFields(new OrderItemDTO(0L, 1))).containsExactly("productId");
        assertThat(violatedFields(new OrderItemDTO(-1L, 1))).containsExactly("productId");
    }

    @Test
    void nonPositiveQuantityShouldBeRejected() {
        assertThat(violatedFields(new OrderItemDTO(1L, 0))).containsExactly("quantity");
        assertThat(violatedFields(new OrderItemDTO(1L, -1))).containsExactly("quantity");
    }
}