package com.eventalert.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    private static final String OPERATOR_USER = "test-operator";
    private static final String OPERATOR_PASSWORD = "test-operator-password";
    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void postEventWithoutApiKeyIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/events")).andExpect(status().isUnauthorized());
    }

    @Test
    void postEventWithInvalidApiKeyIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/events").header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, "wrong-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postEventWithValidApiKeyReachesApplicationWithoutCsrf() throws Exception {
        mockMvc.perform(post("/api/events")
                        .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void postEventWithOperatorBasicOnlyIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postEventWithBothApiKeyAndOperatorBasicUsesIngestChain() throws Exception {
        mockMvc.perform(post("/api/events")
                        .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                        .with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void operatorApiWithoutBasicIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
    }

    @Test
    void operatorApiWithIngestApiKeyOnlyIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/alerts").header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void operatorReadWithInvalidBasicIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/alerts").with(httpBasic(OPERATOR_USER, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void operatorReadWithInvalidUsernameIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/alerts").with(httpBasic("wrong-user", OPERATOR_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @MethodSource("approvedOperatorReadEndpoints")
    void approvedOperatorReadEndpointsSucceed(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))).andExpect(status().isOk());
    }

  private static Stream<Arguments> approvedOperatorReadEndpoints() {
        return Stream.of(
                Arguments.of(get("/api/events")),
                Arguments.of(get("/api/alerts")),
                Arguments.of(get("/api/deliveries")),
                Arguments.of(get("/admin")));
    }

    @ParameterizedTest
    @MethodSource("unapprovedRoutes")
    void unapprovedRoutesAreDenied(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))).andExpect(status().isForbidden());
    }

    private static Stream<Arguments> unapprovedRoutes() {
        return Stream.of(
                Arguments.of(get("/health")),
                Arguments.of(get("/api/alerts/nested/extra")),
                Arguments.of(put("/api/alerts/nested/extra")),
                Arguments.of(delete("/api/alerts/nested/extra")),
                Arguments.of(get("/api/unknown")));
    }

    @Test
    void csrfTokenEndpointRequiresOperator() throws Exception {
        mockMvc.perform(get("/api/csrf")).andExpect(status().isUnauthorized());
    }

    @Test
    void csrfTokenEndpointReturnsTokenAndSetsCookie() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andReturn();

        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isNotBlank();
        assertThat(cookie.isHttpOnly()).isTrue();
    }

    @Test
    void operatorStateChangingWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/api/alerts").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorStateChangingWithValidCsrfCookieAndHeaderSucceeds() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String token =
                JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.token");

        mockMvc.perform(post("/api/alerts")
                        .with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "name": "csrf-test",
                                  "enabled": true,
                                  "eventType": "BREAKING_NEWS",
                                  "slackEnabled": true
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void operatorStateChangingWithInvalidCsrfTokenIsForbidden() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        mockMvc.perform(post("/api/alerts")
                        .with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", "invalid-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorReadWithoutSubmittedCsrfSucceeds() throws Exception {
        mockMvc.perform(get("/api/alerts").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @MethodSource("unsupportedOperatorReadMethods")
    void unsupportedMethodsOnReadEndpointsAreDenied(
            MockHttpServletRequestBuilder request, boolean requiresCsrf) throws Exception {
        if (requiresCsrf) {
            MvcResult csrfResult = mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                    .andExpect(status().isOk())
                    .andReturn();
            Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
            String token = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.token");
            mockMvc.perform(
                            request.with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                                    .cookie(csrfCookie)
                                    .header("X-XSRF-TOKEN", token))
                    .andExpect(status().isForbidden());
        } else {
            mockMvc.perform(request.with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                    .andExpect(status().isForbidden());
        }
    }

  private static Stream<Arguments> unsupportedOperatorReadMethods() {
        return Stream.of(
                Arguments.of(post("/api/deliveries"), true),
                Arguments.of(put("/api/events"), true),
                Arguments.of(delete("/admin"), true),
                Arguments.of(post("/admin"), true));
    }
}