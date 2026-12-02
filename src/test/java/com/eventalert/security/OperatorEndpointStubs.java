package com.eventalert.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class OperatorEndpointStubs {

    @Bean
    SecurityOperatorStubController securityOperatorStubController() {
        return new SecurityOperatorStubController();
    }
}