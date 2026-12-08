package org.example.auth.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record RegisterRequestDTO(@NotBlank
                                 @Email(regexp ="^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,6}$",
                                         flags = Pattern.Flag.CASE_INSENSITIVE) String email,

                                 @NotBlank @Size(min = 3, max = 50) String username,

                                 // max 72: BCrypt only uses the first 72 bytes of a password
                                 @NotBlank @Size(min = 8, max = 72) String password,

                                 @NotNull(message = "Date of birth is required")
                                 @Past(message = "Date of birth must be in the past")
                                 @JsonFormat(pattern = "yyyy-MM-dd")
                                 LocalDate dateOfBirth) {
}