package com.eventalert.service;

public class DuplicateEventException extends RuntimeException {

    public DuplicateEventException() {
        super("Duplicate event");
    }
}