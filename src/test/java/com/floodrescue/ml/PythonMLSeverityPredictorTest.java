package com.floodrescue.ml;

import com.floodrescue.ml.impl.PythonMLSeverityPredictor;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PythonMLSeverityPredictorTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private PythonMLSeverityPredictor predictor;
    private static final String ML_URL = "http://localhost:5000/predict";

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        predictor = new PythonMLSeverityPredictor(restTemplate, ML_URL);
    }

    private FoodRequest createSampleRequest(int people, boolean immediateDanger) {
        Zone zone = new Zone(1, "Downtown Zone", "HIGH", 5000, 2.5);
        FoodRequest req = new FoodRequest();
        req.setRequestId(101L);
        req.setZone(zone);
        req.setPeopleAffected(people);
        req.setImmediateDanger(immediateDanger);
        req.setFoodPacketsRequired(20);
        return req;
    }

    @Test
    @DisplayName("Successful prediction parses CRITICAL severity, confidence, and model version")
    void testPredictSeveritySuccess() {
        String jsonResponse = """
                {
                    "severity": "CRITICAL",
                    "confidence": 0.94,
                    "status": "SUCCESS",
                    "model_version": "stub-0.1.0"
                }
                """;

        mockServer.expect(requestTo(ML_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        FoodRequest request = createSampleRequest(15, true);
        SeverityPredictionResult result = predictor.predictSeverity(request);

        mockServer.verify();
        assertTrue(result.isSuccess());
        assertEquals(Severity.CRITICAL, result.getSeverity());
        assertEquals(0.94, result.getConfidence());
        assertEquals("stub-0.1.0", result.getModelVersion());
        assertNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Prediction handles all standard severity labels: HIGH, MEDIUM, LOW")
    void testPredictSeverityAllLabels() {
        for (Severity expected : List.of(Severity.HIGH, Severity.MEDIUM, Severity.LOW)) {
            mockServer.reset();
            String jsonResponse = String.format("""
                    {
                        "severity": "%s",
                        "confidence": 0.85,
                        "status": "SUCCESS",
                        "model_version": "stub-0.1.0"
                    }
                    """, expected.name());

            mockServer.expect(requestTo(ML_URL))
                    .andExpect(method(HttpMethod.POST))
                    .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

            FoodRequest request = createSampleRequest(3, false);
            SeverityPredictionResult result = predictor.predictSeverity(request);

            mockServer.verify();
            assertTrue(result.isSuccess());
            assertEquals(expected, result.getSeverity());
        }
    }

    @Test
    @DisplayName("HTTP 500 error from ML service returns failed result without throwing exception")
    void testPredictSeverityHttpError() {
        mockServer.expect(requestTo(ML_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        FoodRequest request = createSampleRequest(5, false);
        SeverityPredictionResult result = predictor.predictSeverity(request);

        mockServer.verify();
        assertFalse(result.isSuccess());
        assertNull(result.getSeverity());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getErrorMessage().contains("HTTP error 500"));
    }

    @Test
    @DisplayName("Network timeout or connection refused returns failed result gracefully")
    void testPredictSeverityNetworkFailure() {
        mockServer.expect(requestTo(ML_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        FoodRequest request = createSampleRequest(5, false);
        SeverityPredictionResult result = predictor.predictSeverity(request);

        mockServer.verify();
        assertFalse(result.isSuccess());
        assertNull(result.getSeverity());
        assertTrue(result.getErrorMessage().contains("ML service unreachable"));
    }

    @Test
    @DisplayName("Malformed JSON response without severity field returns failed result")
    void testPredictSeverityMissingSeverityField() {
        String jsonResponse = """
                {
                    "status": "SUCCESS",
                    "confidence": 0.50
                }
                """;

        mockServer.expect(requestTo(ML_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        FoodRequest request = createSampleRequest(5, false);
        SeverityPredictionResult result = predictor.predictSeverity(request);

        mockServer.verify();
        assertFalse(result.isSuccess());
        assertNull(result.getSeverity());
        assertTrue(result.getErrorMessage().contains("missing 'severity' field"));
    }

    @Test
    @DisplayName("Unrecognized severity label from ML service returns failed result")
    void testPredictSeverityUnrecognizedLabel() {
        String jsonResponse = """
                {
                    "severity": "SUPER_URGENT_CRITICAL",
                    "confidence": 0.99
                }
                """;

        mockServer.expect(requestTo(ML_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        FoodRequest request = createSampleRequest(5, false);
        SeverityPredictionResult result = predictor.predictSeverity(request);

        mockServer.verify();
        assertFalse(result.isSuccess());
        assertNull(result.getSeverity());
        assertTrue(result.getErrorMessage().contains("Unrecognized severity label"));
    }

    @Test
    @DisplayName("Null request argument returns failed result safely")
    void testPredictSeverityNullRequest() {
        SeverityPredictionResult result = predictor.predictSeverity(null);
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("cannot be null"));
    }
}
