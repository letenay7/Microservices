package org.example.product.entity;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ProductEntityValidationTests {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Product validProduct() {
        return Product.builder()
                .name("Laptop")
                .description("Portable computer")
                .price(new BigDecimal("1299.99"))
                .quantity(5)
                .createdBy("alice")
                .build();
    }

    private Set<String> violatedFields(Product product) {
        return validator.validate(product).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validProductShouldHaveNoViolations() {
        assertThat(violatedFields(validProduct())).isEmpty();
    }

    @Test
    void nullNameShouldBeRejected() {
        Product product = validProduct();
        product.setName(null);

        assertThat(violatedFields(product)).containsExactly("name");
    }

    @Test
    void blankNameShouldBeRejected() {
        Product product = validProduct();
        product.setName("   ");

        assertThat(violatedFields(product)).containsExactly("name");
    }

    @Test
    void nullDescriptionShouldBeRejected() {
        Product product = validProduct();
        product.setDescription(null);

        assertThat(violatedFields(product)).containsExactly("description");
    }

    @Test
    void blankDescriptionShouldBeRejected() {
        Product product = validProduct();
        product.setDescription("   ");

        assertThat(violatedFields(product)).containsExactly("description");
    }

    @Test
    void nullPriceShouldBeRejected() {
        Product product = validProduct();
        product.setPrice(null);

        assertThat(violatedFields(product)).containsExactly("price");
    }

    @Test
    void nullQuantityShouldBeRejected() {
        Product product = validProduct();
        product.setQuantity(null);

        assertThat(violatedFields(product)).containsExactly("quantity");
    }

    @Test
    void nullCreatedByShouldBeRejected() {
        Product product = validProduct();
        product.setCreatedBy(null);

        assertThat(violatedFields(product)).containsExactly("createdBy");
    }

    @Test
    void blankCreatedByShouldBeRejected() {
        Product product = validProduct();
        product.setCreatedBy("   ");

        assertThat(violatedFields(product)).containsExactly("createdBy");
    }
}