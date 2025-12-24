package com.devsec.bamboo.exception;

/**
 * Exception thrown when the DevSec binary cannot be found or downloaded.
 */
public class BinaryNotFoundException extends DevSecException {

    public BinaryNotFoundException(String message) {
        super(ErrorCode.BINARY_NOT_FOUND, message);
    }

    public BinaryNotFoundException(String message, String userMessage) {
        super(ErrorCode.BINARY_NOT_FOUND, message, userMessage);
    }

    public BinaryNotFoundException(String message, Throwable cause) {
        super(ErrorCode.BINARY_NOT_FOUND, message, cause);
    }

    public BinaryNotFoundException(String message, String userMessage, Throwable cause) {
        super(ErrorCode.BINARY_NOT_FOUND, message, userMessage, cause);
    }
}
