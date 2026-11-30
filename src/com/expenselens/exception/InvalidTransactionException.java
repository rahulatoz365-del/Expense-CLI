package com.expenselens.exception;

public class InvalidTransactionException extends RuntimeException {
    private final int lineNumber;

    public InvalidTransactionException(String message, int lineNumber) {
        super("Line " + lineNumber + ": " + message);
        this.lineNumber = lineNumber;
    }

    public InvalidTransactionException(String message, Throwable cause, int lineNumber) {
        super("Line " + lineNumber + ": " + message, cause);
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}