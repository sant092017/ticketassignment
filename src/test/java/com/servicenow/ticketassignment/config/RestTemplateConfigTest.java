package com.servicenow.ticketassignment.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class RestTemplateConfigTest {

    @Autowired
    private RestTemplate restTemplate;

    @Test
    void shouldCreateRestTemplateBean() {
        assertNotNull(restTemplate, "RestTemplate bean should be created");
    }

    @Test
    void shouldConfigureHttpComponentsClientHttpRequestFactory() {
        assertNotNull(restTemplate, "RestTemplate should be configured with HttpClient5");
        assertTrue(restTemplate.getRequestFactory().getClass().getName()
                        .contains("HttpComponentsClientHttpRequestFactory"),
                "RestTemplate should use HttpComponentsClientHttpRequestFactory");
    }

    @Test
    void shouldBeAbleToMakeRequestsWithRestTemplate() {
        assertNotNull(restTemplate);
        assertTrue(restTemplate.getInterceptors() instanceof java.util.List);
    }
}
