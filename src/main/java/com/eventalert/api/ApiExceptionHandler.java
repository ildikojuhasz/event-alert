package com.eventalert.api;

import com.eventalert.api.dto.AlertRequestJsonException;
import com.eventalert.api.dto.ApiErrorResponse;
import com.eventalert.api.dto.EventIngestRequestJsonException;
import com.eventalert.service.AlertNotFoundException;
import com.eventalert.service.AlertValidationException;
import com.eventalert.service.DuplicateEventException;
import com.eventalert.service.EventIngestValidationException;
import com.eventalert.service.InvalidAlertIdException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(EventIngestValidationException.class)
    ResponseEntity<ApiErrorResponse> handleValidation(EventIngestValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(EventIngestRequestJsonException.class)
    ResponseEntity<ApiErrorResponse> handleIngestJson(EventIngestRequestJsonException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(AlertRequestJsonException.class)
    ResponseEntity<ApiErrorResponse> handleAlertJson(AlertRequestJsonException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(AlertValidationException.class)
    ResponseEntity<ApiErrorResponse> handleAlertValidation(AlertValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(AlertNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleAlertNotFound(AlertNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse("NOT_FOUND", ex.getMessage(), List.of()));
    }

    @ExceptionHandler(InvalidAlertIdException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidAlertId(InvalidAlertIdException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", ex.getMessage(), List.of()));
    }

    @ExceptionHandler(DuplicateEventException.class)
    ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateEventException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse("DUPLICATE_EVENT", ex.getMessage(), List.of()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getCause();
        if (cause instanceof UnrecognizedPropertyException unknownPropertyException) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiErrorResponse(
                                    "VALIDATION_ERROR",
                                    "Unknown JSON property",
                                    List.of(unknownPropertyException.getPropertyName())));
        }
        if (cause instanceof MismatchedInputException mismatched) {
            String path = mismatched.getPathReference();
            String detail = path != null ? path + ": incorrect JSON type" : "Incorrect JSON type";
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiErrorResponse("VALIDATION_ERROR", "Invalid JSON request body", List.of(detail)));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("VALIDATION_ERROR", "Malformed JSON request body", List.of()));
    }
}