package com.eventalert.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AppSecurityProperties.class)
public class SecurityConfig {

    public static final String OPERATOR_AUTHORITY = "OPERATOR";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService operatorUserDetailsService(AppSecurityProperties properties, PasswordEncoder passwordEncoder) {
        return new InMemoryUserDetailsManager(
                User.withUsername(properties.getOperatorUsername())
                        .password(passwordEncoder.encode(properties.getOperatorPassword()))
                        .authorities(OPERATOR_AUTHORITY)
                        .build());
    }

    @Bean
    @Order(1)
    SecurityFilterChain ingestSecurityFilterChain(HttpSecurity http, AppSecurityProperties properties)
            throws Exception {
        IngestApiKeyAuthenticationFilter ingestFilter = new IngestApiKeyAuthenticationFilter(properties.getIngestApiKey());

        http.securityMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/events"))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().hasAuthority(IngestApiKeyAuthenticationFilter.INGEST_AUTHORITY))
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(form -> form.disable())
                .addFilterBefore(ingestFilter, BasicAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain operatorSecurityFilterChain(HttpSecurity http) throws Exception {
        CookieCsrfTokenRepository tokenRepository = new CookieCsrfTokenRepository();
        tokenRepository.setCookiePath("/");

        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        requestHandler.setCsrfRequestAttributeName(null);

        http.csrf(csrf ->
                        csrf.csrfTokenRepository(tokenRepository).csrfTokenRequestHandler(requestHandler))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                                        .requestMatchers(HttpMethod.GET, "/api/events")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.POST, "/api/alerts")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.GET, "/api/alerts")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.GET, "/api/alerts/*")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.PUT, "/api/alerts/*")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.DELETE, "/api/alerts/*")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.GET, "/api/deliveries")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.GET, "/admin")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .requestMatchers(HttpMethod.GET, "/api/csrf")
                                        .hasAuthority(OPERATOR_AUTHORITY)
                                        .anyRequest()
                                        .denyAll())
                .httpBasic(Customizer.withDefaults());

        return http.build();
    }
}