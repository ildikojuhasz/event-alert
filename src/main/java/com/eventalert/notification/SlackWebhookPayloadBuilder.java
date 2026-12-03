package com.eventalert.notification;

public final class SlackWebhookPayloadBuilder {

    private SlackWebhookPayloadBuilder() {}

    public static String buildPayloadJson(String text) {
        String escaped = escapeSlackPlainText(text)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
        return "{\"text\":\"" + escaped + "\",\"mrkdwn\":false,\"link_names\":false}";
    }

    static String escapeSlackPlainText(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}