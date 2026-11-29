package org.example.product.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRequestDTOValidationTests {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private ProductRequestDTO validRequest() {
        return new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                new BigDecimal("1299.99"),
                5);
    }

    private Set<String> violatedFields(ProductRequestDTO request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestShouldHaveNoViolations() {
        assertThat(violatedFields(validRequest())).isEmpty();
    }

    @Test
    void zeroPriceAndQuantityShouldBeAccepted() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                BigDecimal.ZERO,
                0);

        assertThat(violatedFields(request)).isEmpty();
    }

    @Test
    void nullNameShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                null,
                "Portable computer",
                new BigDecimal("10.00"),
                1);

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void blankNameShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "   ",
                        "Portable computer",
                        new BigDecimal("10.00"),
                        1);

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void nullDescriptionShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                null,
                new BigDecimal("10.00"),
                1);

        assertThat(violatedFields(request)).containsExactly("description");
    }

    @Test
    void blankDescriptionShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "   ",
                new BigDecimal("10.00"),
                1);

        assertThat(violatedFields(request)).containsExactly("description");
    }

    @Test
    void nullPriceShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                null,
                1);

        assertThat(violatedFields(request)).containsExactly("price");
    }

    @Test
    void negativePriceShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                new BigDecimal("-0.01"),
                1);

        assertThat(violatedFields(request)).containsExactly("price");
    }

    @Test
    void nullQuantityShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                new BigDecimal("10.00"),
                null);

        assertThat(violatedFields(request)).containsExactly("quantity");
    }

    @Test
    void negativeQuantityShouldBeRejected() {
        ProductRequestDTO request = new ProductRequestDTO(
                "Laptop",
                "Portable computer",
                new BigDecimal("10.00"),
                -1);

        assertThat(violatedFields(request)).containsExactly("quantity");
    }
}