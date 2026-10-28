package com.intellichat.service;

/**
 * Custom exception representing errors during AI service communication.
 * Distinguishes between network failures, authentication issues, rate limits, and parsing bugs.
 */
public class AIException extends Exception {

    public enum ErrorType {
        NETWORK_ERROR,
        AUTHENTICATION_ERROR,
        RATE_LIMIT_EXCEEDED,
        API_ERROR,
        INVALID_RESPONSE,
        EMPTY_INPUT,
        CONFIGURATION_ERROR
    }

    private final ErrorType errorType;
    private final int statusCode;
    private final String troubleshootingTip;

    public AIException(ErrorType errorType, String message, int statusCode, String troubleshootingTip, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
        this.statusCode = statusCode;
        this.troubleshootingTip = troubleshootingTip;
    }

    public AIException(ErrorType errorType, String message, int statusCode, String troubleshootingTip) {
        this(errorType, message, statusCode, troubleshootingTip, null);
    }

    public AIException(ErrorType errorType, String message) {
        this(errorType, message, -1, null, null);
    }

    public AIException(ErrorType errorType, String message, Throwable cause) {
        this(errorType, message, -1, null, cause);
    }

    public ErrorType getErrorType() {
        return errorType;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getTroubleshootingTip() {
        return troubleshootingTip;
    }

    /**
     * Returns a clear, human-readable description for UI display.
     */
    public String getFormattedUserMessage() {
        StringBuilder sb = new StringBuilder();
        sb.append(getMessage());
        if (statusCode > 0) {
            sb.append(" (HTTP ").append(statusCode).append(")");
        }
        if (troubleshootingTip != null && !troubleshootingTip.isBlank()) {
            sb.append("\nTip: ").append(troubleshootingTip);
        }
        return sb.toString();
    }
}
