package com.eventalert.api.dto;

import com.eventalert.domain.EventType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.NullNode;

public final class AlertRequestParser {

    private static final Set<String> ALLOWED =
            Set.of(
                    "name",
                    "enabled",
                    "eventType",
                    "keywords",
                    "criteriaSymbol",
                    "minAbsChangePercent",
                    "minMagnitude",
                    "emailTo",
                    "slackEnabled");

    private AlertRequestParser() {}

    public static AlertUpsertRequest parse(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw new AlertRequestJsonException("Request body must be a JSON object", List.of());
        }
        List<String> unknown = new ArrayList<>();
        for (String name : iterable(root)) {
            if (!ALLOWED.contains(name)) {
                unknown.add(name);
            }
        }
        if (!unknown.isEmpty()) {
            unknown.sort(String::compareTo);
            throw new AlertRequestJsonException("Unknown JSON property", unknown);
        }

        AlertUpsertRequest request = new AlertUpsertRequest();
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
                    case "name", "criteriaSymbol", "emailTo" -> assignText(request, field, node);
                    case "eventType" -> assignEventType(request, node);
                    case "enabled", "slackEnabled" -> assignBoolean(request, field, node);
                    case "keywords" -> assignKeywords(request, node);
                    case "minAbsChangePercent", "minMagnitude" -> assignNumber(request, field, node);
                    default -> throw new IllegalStateException();
                }
            }
        }

        request.setPresentFields(present);
        return request;
    }

    private static Iterable<String> iterable(JsonNode root) {
        List<String> names = new ArrayList<>();
        var it = root.propertyNames().iterator();
        while (it.hasNext()) {
            names.add(it.next());
        }
        return names;
    }

    private static void assignNull(AlertUpsertRequest request, String field) {
        switch (field) {
            case "name" -> request.setName(null);
            case "enabled" -> request.setEnabled(null);
            case "eventType" -> request.setEventType(null);
            case "keywords" -> {
                request.setKeywordsPresent(true);
                request.setKeywords(null);
            }
            case "criteriaSymbol" -> request.setCriteriaSymbol(null);
            case "minAbsChangePercent" -> request.setMinAbsChangePercent(null);
            case "minMagnitude" -> request.setMinMagnitude(null);
            case "emailTo" -> request.setEmailTo(null);
            case "slackEnabled" -> request.setSlackEnabled(null);
            default -> throw new IllegalStateException();
        }
    }

    private static void assignText(AlertUpsertRequest request, String field, JsonNode node) {
        if (!node.isString()) {
            throw typeError(field, "string");
        }
        String value = node.asString();
        switch (field) {
            case "name" -> request.setName(value);
            case "criteriaSymbol" -> request.setCriteriaSymbol(value);
            case "emailTo" -> request.setEmailTo(value);
            default -> throw new IllegalStateException();
        }
    }

    private static void assignBoolean(AlertUpsertRequest request, String field, JsonNode node) {
        if (!node.isBoolean()) {
            throw typeError(field, "boolean");
        }
        if (field.equals("enabled")) {
            request.setEnabled(node.asBoolean());
        } else {
            request.setSlackEnabled(node.asBoolean());
        }
    }

    private static void assignEventType(AlertUpsertRequest request, JsonNode node) {
        if (!node.isString()) {
            throw typeError("eventType", "string enum name");
        }
        try {
            request.setEventType(EventType.valueOf(node.asString()));
        } catch (IllegalArgumentException ex) {
            throw new AlertRequestJsonException("Invalid eventType value", List.of(node.asString()));
        }
    }

    private static void assignKeywords(AlertUpsertRequest request, JsonNode node) {
        if (!node.isArray()) {
            throw typeError("keywords", "array");
        }
        request.setKeywordsPresent(true);
        List<String> keywords = new ArrayList<>();
        for (JsonNode element : node) {
            if (element == null || element.isNull()) {
                throw new AlertRequestJsonException("keywords must not contain null elements", List.of("keywords"));
            }
            if (!element.isString()) {
                throw typeError("keywords", "array of strings");
            }
            keywords.add(element.asString());
        }
        request.setKeywords(keywords);
    }

    private static void assignNumber(AlertUpsertRequest request, String field, JsonNode node) {
        if (!node.isNumber()) {
            throw typeError(field, "number");
        }
        if (field.equals("minAbsChangePercent")) {
            request.setMinAbsChangePercent(node.asDouble());
        } else {
            request.setMinMagnitude(node.asDouble());
        }
    }

    private static AlertRequestJsonException typeError(String field, String expectedType) {
        return new AlertRequestJsonException(field + " must be a JSON " + expectedType, List.of(field));
    }
}