package com.eventalert.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

public final class OperatorCsrfTestSupport {

    private static final String OPERATOR_USER = "test-operator";
    private static final String OPERATOR_PASSWORD = "test-operator-password";

    private OperatorCsrfTestSupport() {}

    public static MockHttpServletRequestBuilder operatorPost(MockMvc mockMvc, String path, String body)
            throws Exception {
        return withCsrf(mockMvc, post(path), body);
    }

    public static MockHttpServletRequestBuilder operatorPut(MockMvc mockMvc, String path, String body)
            throws Exception {
        return withCsrf(mockMvc, put(path), body);
    }

    public static MockHttpServletRequestBuilder operatorDelete(MockMvc mockMvc, String path) throws Exception {
        MvcResult csrf = csrf(mockMvc);
        Cookie cookie = csrf.getResponse().getCookie("XSRF-TOKEN");
        String token = JsonPath.read(csrf.getResponse().getContentAsString(), "$.token");
        return delete(path)
                .with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                .cookie(cookie)
                .header("X-XSRF-TOKEN", token);
    }

    public static MockHttpServletRequestBuilder operatorGet(MockMvc mockMvc, String path) {
        return get(path).with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD));
    }

    private static MockHttpServletRequestBuilder withCsrf(MockMvc mockMvc, MockHttpServletRequestBuilder builder, String body)
            throws Exception {
        MvcResult csrf = csrf(mockMvc);
        Cookie cookie = csrf.getResponse().getCookie("XSRF-TOKEN");
        String token = JsonPath.read(csrf.getResponse().getContentAsString(), "$.token");
        return builder.with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                .cookie(cookie)
                .header("X-XSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MvcResult csrf(MockMvc mockMvc) throws Exception {
        return mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andReturn();
    }
}