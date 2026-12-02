package com.eventalert.api;

import com.eventalert.service.InvalidAlertIdException;
import java.util.UUID;
import java.util.regex.Pattern;

public final class AlertIdParser {

    private static final Pattern CANONICAL_UUID =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private AlertIdParser() {}

    public static UUID parseCanonical(String id) {
        if (id == null || !CANONICAL_UUID.matcher(id).matches()) {
            throw new InvalidAlertIdException(id);
        }
        return UUID.fromString(id);
    }
}