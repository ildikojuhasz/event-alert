package com.eventalert.notification;

public final class NotificationFailureDescriptions {

    public static final String MISSING_EMAIL_RECIPIENT = "EMAIL delivery missing captured recipient";
    public static final String MISSING_SMTP_HOST = "SMTP host is not configured";
    public static final String INVALID_SMTP_PORT = "SMTP port is missing or invalid";
    public static final String MISSING_MAIL_FROM = "Sender address is not configured";
    public static final String INVALID_MAIL_FROM = "Sender address is invalid";
    public static final String MISSING_SMTP_CREDENTIALS = "SMTP credentials are required when authentication is enabled";
    public static final String SMTP_AUTHENTICATION_FAILED = "SMTP authentication failed";
    public static final String SMTP_COMMUNICATION_FAILED = "SMTP communication failed";
    public static final String SMTP_TIMEOUT = "SMTP communication timed out";
    public static final String MISSING_SLACK_WEBHOOK = "Slack webhook URL is not configured";
    public static final String INVALID_SLACK_WEBHOOK = "Slack webhook URL is invalid";
    public static final String SLACK_HTTP_FAILURE = "Slack webhook returned an error response";
    public static final String SLACK_COMMUNICATION_FAILED = "Slack communication failed";
    public static final String SLACK_TIMEOUT = "Slack communication timed out";
    public static final String UNSUPPORTED_CHANNEL = "Notification channel is not available";
    public static final String TRANSPORT_FAILURE = "Notification transport failed";

    private NotificationFailureDescriptions() {}
}