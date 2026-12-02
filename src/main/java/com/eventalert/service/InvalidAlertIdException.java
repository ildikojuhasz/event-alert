package com.eventalert.service;

public class InvalidAlertIdException extends RuntimeException {

    public InvalidAlertIdException(String id) {
        super("Invalid alert id: " + id);
    }
}