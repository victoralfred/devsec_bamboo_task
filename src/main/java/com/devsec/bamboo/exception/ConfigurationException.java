package com.devsec.bamboo.exception;

/**
 * Exception thrown when there is an invalid configuration.
 */
public class ConfigurationException extends DevSecException {

    public ConfigurationException(String message) {
        super(ErrorCode.INVALID_CONFIGURATION, message);
    }

    public ConfigurationException(String message, String userMessage) {
        super(ErrorCode.INVALID_CONFIGURATION, message, userMessage);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(ErrorCode.INVALID_CONFIGURATION, message, cause);
    }

    public ConfigurationException(String message, String userMessage, Throwable cause) {
        super(ErrorCode.INVALID_CONFIGURATION, message, userMessage, cause);
    }
}
