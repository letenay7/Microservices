package org.example.order.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OrderRequestDTOValidationTests {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(OrderRequestDTO request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestShouldHaveNoViolations() {
        OrderRequestDTO request = new OrderRequestDTO(List.of(new OrderItemDTO(1L, 2)));

        assertThat(violatedFields(request)).isEmpty();
    }

    @Test
    void nullItemsShouldBeRejected() {
        OrderRequestDTO request = new OrderRequestDTO(null);

        assertThat(violatedFields(request)).containsExactly("items");
    }

    @Test
    void emptyItemsShouldBeRejected() {
        OrderRequestDTO request = new OrderRequestDTO(List.of());

        assertThat(violatedFields(request)).containsExactly("items");
    }

    @Test
    void invalidItemFieldsShouldBeRejected() {
        OrderRequestDTO request = new OrderRequestDTO(List.of(new OrderItemDTO(null, 0)));

        assertThat(violatedFields(request)).containsExactlyInAnyOrder("items[0].productId", "items[0].quantity");
    }
}