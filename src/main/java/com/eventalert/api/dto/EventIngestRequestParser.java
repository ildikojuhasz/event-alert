package com.eventalert.api.dto;

import com.eventalert.domain.EventType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.NullNode;

public final class EventIngestRequestParser {

    private static final Set<String> ALLOWED =
            Set.of(
                    "source",
                    "externalId",
                    "eventType",
                    "occurredAt",
                    "title",
                    "summary",
                    "symbol",
                    "changePercent",
                    "magnitude");

    private EventIngestRequestParser() {}

    public static EventIngestRequest parse(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw new EventIngestRequestJsonException(
                    "Request body must be a JSON object", List.of());
        }

        List<String> unknown = new ArrayList<>();
        Iterator<String> fields = root.propertyNames().iterator();
        while (fields.hasNext()) {
            String name = fields.next();
            if (!ALLOWED.contains(name)) {
                unknown.add(name);
            }
        }
        if (!unknown.isEmpty()) {
            unknown.sort(String::compareTo);
            throw new EventIngestRequestJsonException("Unknown JSON property", unknown);
        }

        EventIngestRequest request = new EventIngestRequest();
        Set<String> present = new LinkedHashSet<>();

        for (String field : ALLOWED) {
            if (root.has(field)) {
                present.add(field);
                JsonNode node = root.get(field);
                if (node == null || node instanceof NullNode || node.isNull()) {
                    assignNull(request, field);
                    continue;
                }
                switch (field) {
                    case "source", "externalId", "occurredAt", "title", "summary", "symbol" ->
                            assignText(request, field, node);
                    case "eventType" -> assignEventType(request, node);
                    case "changePercent", "magnitude" -> assignNumber(request, field, node);
                    default -> throw new IllegalStateException("unexpected field " + field);
                }
            }
        }

        request.setPresentFields(present);
        return request;
    }

    private static void assignNull(EventIngestRequest request, String field) {
        switch (field) {
            case "source" -> request.setSource(null);
            case "externalId" -> request.setExternalId(null);
            case "eventType" -> request.setEventType(null);
            case "occurredAt" -> request.setOccurredAt(null);
            case "title" -> request.setTitle(null);
            case "summary" -> request.setSummary(null);
            case "symbol" -> request.setSymbol(null);
            case "changePercent" -> request.setChangePercent(null);
            case "magnitude" -> request.setMagnitude(null);
            default -> throw new IllegalStateException();
        }
    }

    private static void assignText(EventIngestRequest request, String field, JsonNode node) {
        if (!node.isString()) {
            throw typeError(field, "string");
        }
        String value = node.asString();
        switch (field) {
            case "source" -> request.setSource(value);
            case "externalId" -> request.setExternalId(value);
            case "occurredAt" -> request.setOccurredAt(value);
            case "title" -> request.setTitle(value);
            case "summary" -> request.setSummary(value);
            case "symbol" -> request.setSymbol(value);
            default -> throw new IllegalStateException();
        }
    }

    private static void assignEventType(EventIngestRequest request, JsonNode node) {
        if (!node.isString()) {
            throw typeError("eventType", "string enum name");
        }
        try {
            request.setEventType(EventType.valueOf(node.asString()));
        } catch (IllegalArgumentException ex) {
            throw new EventIngestRequestJsonException(
                    "Invalid eventType value", List.of(node.asString()));
        }
    }

    private static void assignNumber(EventIngestRequest request, String field, JsonNode node) {
        if (!node.isNumber()) {
            throw typeError(field, "number");
        }
        double value = node.asDouble();
        if (field.equals("changePercent")) {
            request.setChangePercent(value);
        } else {
            request.setMagnitude(value);
        }
    }

    private static EventIngestRequestJsonException typeError(String field, String expectedType) {
        return new EventIngestRequestJsonException(
                field + " must be a JSON " + expectedType, List.of(field));
    }
}