package com.eventalert.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.repository.AlertRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(OperatorEndpointStubs.class)
class OperatorRealHttpSecurityIntegrationTest {

    private static final String OPERATOR_USER = "test-operator";
    private static final String OPERATOR_PASSWORD = "test-operator-password";
    private static final String INGEST_KEY = "test-ingest-key";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private AlertRepository alertRepository;

    private HttpClient httpClient;
    private String baseUrl;

    @BeforeEach
    void setUp() {
        alertRepository.deleteAll();
        httpClient =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .cookieHandler(new java.net.CookieManager())
                        .build();
        baseUrl = "http://localhost:" + port;
    }

    @Test
    void createAlertWithValidCsrfReturns201() throws Exception {
        String csrfToken = fetchCsrfToken();
        String body =
                """
                {
                  "name": "real-http",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true
                }
                """;

        HttpResponse<String> response = postAlerts(body, csrfToken);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat((String) JsonPath.read(response.body(), "$.id")).isNotBlank();
    }

    @Test
    void postAlertsWithoutCsrfHeaderReturns403() throws Exception {
        fetchCsrfToken();
        long before = alertRepository.count();

        HttpResponse<String> response =
                postAlerts("{}", null);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(alertRepository.count()).isEqualTo(before);
    }

    @Test
    void postAlertsWithInvalidCsrfTokenReturns403() throws Exception {
        fetchCsrfToken();

        HttpResponse<String> response = postAlerts("{}", "not-a-valid-csrf-token");

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(alertRepository.count()).isZero();
    }

    @Test
    void protectedGetWithInvalidOperatorCredentialsReturns401() throws Exception {
        HttpResponse<String> response = get("/api/alerts", "bad-user", "bad-password", null);

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void unauthenticatedGetErrorReturns401() throws Exception {
        HttpResponse<String> response = get("/error", null, null, null);

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void authenticatedGetErrorReturns403() throws Exception {
        HttpResponse<String> response = get("/error", OPERATOR_USER, OPERATOR_PASSWORD, null);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void ingestApiKeyCannotAccessOperatorAlerts() throws Exception {
        HttpResponse<String> response =
                exchange(
                        HttpRequest.newBuilder()
                                .uri(URI.create(baseUrl + "/api/alerts"))
                                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                .GET()
                                .build());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    private String fetchCsrfToken() throws IOException, InterruptedException {
        HttpResponse<String> response = get("/api/csrf", OPERATOR_USER, OPERATOR_PASSWORD, null);
        assertThat(response.statusCode()).isEqualTo(200);
        return JsonPath.read(response.body(), "$.token");
    }

    private HttpResponse<String> postAlerts(String jsonBody, String csrfHeader) throws IOException, InterruptedException {
        HttpRequest.Builder builder =
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + "/api/alerts"))
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(OPERATOR_USER, OPERATOR_PASSWORD))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody));

        if (csrfHeader != null) {
            builder.header("X-XSRF-TOKEN", csrfHeader);
        }

        return exchange(builder.build());
    }

    private HttpResponse<String> get(String path, String username, String password, String csrfHeader)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(baseUrl + path)).GET();

        if (username != null && password != null) {
            builder.header(HttpHeaders.AUTHORIZATION, basicAuth(username, password));
        }
        if (csrfHeader != null) {
            builder.header("X-XSRF-TOKEN", csrfHeader);
        }

        return exchange(builder.build());
    }

    private HttpResponse<String> exchange(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        syncCsrfCookieIntoClient(request, response);
        return response;
    }

    private void syncCsrfCookieIntoClient(HttpRequest request, HttpResponse<String> response) {
        Optional<String> setCookie = response.headers().firstValue("set-cookie");
        if (setCookie.isEmpty()) {
            return;
        }
        String cookieHeader = setCookie.get();
        if (!cookieHeader.startsWith("XSRF-TOKEN=")) {
            return;
        }
        String tokenValue = cookieHeader.substring("XSRF-TOKEN=".length());
        int end = tokenValue.indexOf(';');
        if (end > 0) {
            tokenValue = tokenValue.substring(0, end);
        }
        java.net.CookieManager manager = (java.net.CookieManager) httpClient.cookieHandler().orElseThrow();
        try {
            manager
                    .getCookieStore()
                    .add(
                            URI.create(baseUrl),
                            new java.net.HttpCookie("XSRF-TOKEN", tokenValue));
        } catch (Exception ignored) {
            // Cookie handler already stores Set-Cookie from HttpClient; manual add is a fallback.
        }
    }

    private static String basicAuth(String username, String password) {
        String encoded =
                Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        return "Basic " + encoded;
    }
}