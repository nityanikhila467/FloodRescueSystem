package com.floodrescue.controller;

import com.floodrescue.exception.GlobalExceptionHandler;
import com.floodrescue.exception.ValidationException;
import com.floodrescue.exception.ZoneNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @RestController
    static class TestFaultyController {

        @GetMapping("/test/validation-error")
        void throwValidationException() {
            Map<String, String> errors = new HashMap<>();
            errors.put("zoneId", "Zone ID is required");
            errors.put("selectedTypes", "At least one type must be selected");
            throw new ValidationException("Validation failed for emergency report", errors);
        }

        @GetMapping("/test/zone-not-found")
        void throwZoneNotFoundException() {
            throw new ZoneNotFoundException(404);
        }

        @GetMapping("/test/resource-not-found")
        void throwResourceNotFoundException() {
            throw new IllegalArgumentException("Emergency request not found with ID: 123");
        }

        @GetMapping("/test/bad-argument")
        void throwBadArgumentException() {
            throw new IllegalArgumentException("Invalid input argument provided");
        }

        @GetMapping("/test/illegal-state")
        void throwIllegalStateException() {
            throw new IllegalStateException("Cannot assess request in lifecycle status: ASSIGNED");
        }

        @GetMapping("/test/type-mismatch")
        void triggerTypeMismatch(@RequestParam Long number) {
            // Spring will throw MethodArgumentTypeMismatchException if passed a non-numeric string
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestFaultyController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("ValidationException maps to HTTP 400 with structured fieldErrors")
    void testValidationExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/validation-error"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is("Validation failed for emergency report")))
                .andExpect(jsonPath("$.fieldErrors.zoneId", is("Zone ID is required")))
                .andExpect(jsonPath("$.fieldErrors.selectedTypes", is("At least one type must be selected")))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    @DisplayName("ZoneNotFoundException maps to HTTP 404")
    void testZoneNotFoundExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/zone-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", is("Flood zone not found with ID: 404")));
    }

    @Test
    @DisplayName("IllegalArgumentException containing 'not found' maps to HTTP 404")
    void testResourceNotFoundExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/resource-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")));
    }

    @Test
    @DisplayName("IllegalArgumentException with general error maps to HTTP 400")
    void testBadArgumentExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/bad-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")));
    }

    @Test
    @DisplayName("IllegalStateException maps to HTTP 409 Conflict")
    void testIllegalStateExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/illegal-state"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.error", is("Conflict")))
                .andExpect(jsonPath("$.message", is("Cannot assess request in lifecycle status: ASSIGNED")));
    }

    @Test
    @DisplayName("MethodArgumentTypeMismatchException maps to HTTP 400 Bad Request")
    void testTypeMismatchExceptionMapping() throws Exception {
        mockMvc.perform(get("/test/type-mismatch").param("number", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is("Invalid value for parameter 'number': not-a-number")));
    }
}
