package com.devsec.bamboo.exception;

/**
 * Base exception for DevSec plugin errors.
 */
public class DevSecException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String userMessage;

    public DevSecException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.userMessage = message;
    }

    public DevSecException(ErrorCode errorCode, String message, String userMessage) {
        super(message);
        this.errorCode = errorCode;
        this.userMessage = userMessage;
    }

    public DevSecException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.userMessage = message;
    }

    public DevSecException(ErrorCode errorCode, String message, String userMessage, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.userMessage = userMessage;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public enum ErrorCode {
        BINARY_NOT_FOUND(1001, "DevSec binary not found"),
        BINARY_DOWNLOAD_FAILED(1002, "Failed to download DevSec binary"),
        BINARY_EXECUTION_FAILED(1003, "Failed to execute DevSec binary"),
        INVALID_CONFIGURATION(2001, "Invalid task configuration"),
        YAML_GENERATION_FAILED(2002, "Failed to generate pipeline YAML"),
        PIPELINE_VALIDATION_FAILED(3001, "Pipeline validation failed"),
        PIPELINE_EXECUTION_FAILED(3002, "Pipeline execution failed"),
        IO_ERROR(4001, "File system error"),
        NETWORK_ERROR(4002, "Network error");

        private final int code;
        private final String description;

        ErrorCode(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }
    }
}
