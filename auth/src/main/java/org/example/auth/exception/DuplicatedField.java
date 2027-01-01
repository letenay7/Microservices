package org.example.auth.exception;

import lombok.Getter;

import static org.example.auth.exception.UserAlreadyExistsException.SAFE_MESSAGE;

@Getter
public enum DuplicatedField  {
    EMAIL("Email already registered"),
    USERNAME("Username already registered"),
    UNKNOWN(SAFE_MESSAGE);

    private final String safeMessage;

    DuplicatedField(String safeMessage) {
        this.safeMessage = safeMessage;
    }
}