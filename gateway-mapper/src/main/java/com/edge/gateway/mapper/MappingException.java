package com.edge.gateway.mapper;

/**
 * Exception thrown when an error occurs during the mapping process.
 */
public final class MappingException extends RuntimeException {
    public MappingException(String message) {
        super(message);
    }

    public MappingException(String message, Throwable cause) {
        super(message, cause);
    }
}
