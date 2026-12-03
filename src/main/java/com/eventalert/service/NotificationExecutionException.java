package com.eventalert.service;

public class NotificationExecutionException extends RuntimeException {

    public NotificationExecutionException(String message) {
        super(message);
    }

    public NotificationExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}