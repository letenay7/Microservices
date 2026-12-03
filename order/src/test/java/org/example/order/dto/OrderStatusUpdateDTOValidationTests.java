package org.example.order.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.example.order.entity.OrderStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusUpdateDTOValidationTests {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(OrderStatusUpdateDTO request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestShouldHaveNoViolations() {
        OrderStatusUpdateDTO request = new OrderStatusUpdateDTO(OrderStatus.PENDING);

        assertThat(violatedFields(request)).isEmpty();
    }

    @Test
    void nullStatusShouldBeRejected() {
        OrderStatusUpdateDTO request = new OrderStatusUpdateDTO(null);

        assertThat(violatedFields(request)).containsExactly("status");
    }
}