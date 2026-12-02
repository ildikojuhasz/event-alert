package com.eventalert.api.dto;

import java.util.List;

public class ApiErrorResponse {

    private final String code;
    private final String message;
    private final List<String> details;

    public ApiErrorResponse(String code, String message, List<String> details) {
        this.code = code;
        this.message = message;
        this.details = details;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public List<String> getDetails() {
        return details;
    }
}