package org.example.auth.exception;

import lombok.Getter;
import org.springframework.security.core.AuthenticationException;

@Getter
public class UserAlreadyExistsException extends AuthenticationException {
    static final String SAFE_MESSAGE = "An account with the provided email or username " +
            "already exists";

    private final DuplicatedField duplicatedField;

    public UserAlreadyExistsException(String message, DuplicatedField duplicatedField) {
        super(message);
        this.duplicatedField = duplicatedField == null ? DuplicatedField.UNKNOWN : duplicatedField;
    }

    public UserAlreadyExistsException(String message) {
        this(message, DuplicatedField.UNKNOWN);
    }

    public static String getSafeMessage() {
        return SAFE_MESSAGE;
    }
}
