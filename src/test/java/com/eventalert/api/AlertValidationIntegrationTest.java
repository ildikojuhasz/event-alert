package com.eventalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.repository.AlertRepository;
import com.eventalert.service.AlertValidator;
import com.eventalert.support.OperatorCsrfTestSupport;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AlertValidationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AlertRepository alertRepository;

    @BeforeEach
    void clean() {
        alertRepository.deleteAll();
    }

    @ParameterizedTest
    @MethodSource("invalidCreatePayloads")
    void createRejectsInvalidPayload(String payload) throws Exception {
        mockMvc.perform(OperatorCsrfTestSupport.operatorPost(mockMvc, "/api/alerts", payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(alertRepository.count()).isZero();
    }

    private static Stream<String> invalidCreatePayloads() {
        String base =
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true
                }
                """;
        return Stream.of(
                base.replace("\"enabled\": true", "\"enabled\": null"),
                base.replace("\"slackEnabled\": true", "\"slackEnabled\": null"),
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": 0,
                  "slackEnabled": true
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true,
                  "unknown": true
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "MARKET_MOVEMENT",
                  "slackEnabled": false,
                  "emailTo": "a@b.com",
                  "criteriaSymbol": ""
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "MARKET_MOVEMENT",
                  "slackEnabled": false,
                  "emailTo": "a@b.com",
                  "criteriaSymbol": "   "
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true,
                  "magnitude": null
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true,
                  "keywords": ["  "]
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": true,
                  "keywords": ["%s"]
                }
                """
                        .formatted("k".repeat(AlertValidator.MAX_KEYWORD_LENGTH + 1)),
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": false,
                  "emailTo": "not-an-email"
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "slackEnabled": false,
                  "emailTo": "a@b.com, c@d.com"
                }
                """,
                """
                {
                  "name": "x",
                  "enabled": true,
                  "eventType": "MARKET_MOVEMENT",
                  "slackEnabled": false,
                  "emailTo": "a@b.com",
                  "minAbsChangePercent": -1
                }
                """);
    }

    @ParameterizedTest
    @MethodSource("malformedIds")
    void malformedIdReturnsBadRequest(String operation, String path) throws Exception {
        switch (operation) {
            case "GET" -> mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, path))
                    .andExpect(status().isBadRequest());
            case "PUT" -> mockMvc.perform(
                            OperatorCsrfTestSupport.operatorPut(
                                    mockMvc,
                                    path,
                                    """
                                    {
                                      "name": "x",
                                      "enabled": true,
                                      "eventType": "BREAKING_NEWS",
                                      "slackEnabled": true
                                    }
                                    """))
                    .andExpect(status().isBadRequest());
            case "DELETE" -> mockMvc.perform(OperatorCsrfTestSupport.operatorDelete(mockMvc, path))
                    .andExpect(status().isBadRequest());
            default -> throw new IllegalArgumentException(operation);
        }
    }

    private static Stream<String[]> malformedIds() {
        return Stream.of(
                new String[] {"GET", "/api/alerts/not-a-uuid"},
                new String[] {"GET", "/api/alerts/550e8400e29b41d4a716446655440000"},
                new String[] {"PUT", "/api/alerts/short"},
                new String[] {"DELETE", "/api/alerts/123"});
    }

    @Test
    void unknownAlertReturnsNotFound() throws Exception {
        mockMvc.perform(
                        OperatorCsrfTestSupport.operatorGet(
                                mockMvc, "/api/alerts/550e8400-e29b-41d4-a716-446655440000"))
                .andExpect(status().isNotFound());
    }
}