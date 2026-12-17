package org.example.auth.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.example.auth.security.AccessRole;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    @NotBlank
    @Email(regexp ="^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,6}$",
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = "Please provide a valid email address")
    private String email;

    @Column(nullable = false, unique = true)
    @NotBlank
    private String username;

    @Column(nullable = false)
    @NotBlank
    private String password;

    @Column(nullable = false)
    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private EnumSet<AccessRole> roles = EnumSet.noneOf(AccessRole.class);

    public boolean addRole(AccessRole accessRole) {
         return roles.add(accessRole);
    }

    public boolean removeRole(AccessRole accessRole) {
        return roles.remove(accessRole);
    }

    public Set<String> rolesToStringSet() {
        return roles.stream()
                .map(AccessRole::getDisplayName)
                .collect(Collectors.toSet());
    }

    public Set<String> rolesToValueSet() {
        return roles.stream()
                .map(AccessRole::getValue)
                .collect(Collectors.toSet());
    }
}
