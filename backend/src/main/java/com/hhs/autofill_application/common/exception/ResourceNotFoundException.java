package com.hhs.autofill_application.common.exception;

public class ResourceNotFoundException extends RuntimeException {
    // FIXME: Concern about generic type T in the constructor.
    // It should be fine as long as the identifier is of a type that can be converted to a string.
    // Capable of overexposing data in the exception message, so be cautious about what is passed as the identifier.
    public <T> ResourceNotFoundException(String resourceName, T identifier) {
        super("Resource " + resourceName + " not found: " + identifier);
    }
}
