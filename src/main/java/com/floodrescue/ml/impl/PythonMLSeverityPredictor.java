package com.floodrescue.ml.impl;

import com.floodrescue.ml.SeverityPredictionResult;
import com.floodrescue.ml.SeverityPredictor;
import com.floodrescue.ml.dto.MLPredictionRequestDTO;
import com.floodrescue.ml.dto.MLPredictionResponseDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.enums.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

/**
 * Implementation of SeverityPredictor communicating with the Python Flask ML REST microservice.
 * Reference: SRS Section 3.1 (F8), Section 3.2 (ML Interface), Person 1 Master Prompt Section 6
 */
@Component
public class PythonMLSeverityPredictor implements SeverityPredictor {

    private static final Logger log = LoggerFactory.getLogger(PythonMLSeverityPredictor.class);

    private final RestTemplate restTemplate;
    private final String mlServiceUrl;

    public PythonMLSeverityPredictor(
            RestTemplate restTemplate,
            @Value("${ml.service.url:http://localhost:5000/predict}") String mlServiceUrl) {
        this.restTemplate = restTemplate;
        this.mlServiceUrl = mlServiceUrl;
    }

    @Override
    public SeverityPredictionResult predictSeverity(EmergencyRequest request) {
        if (request == null) {
            return SeverityPredictionResult.failure("Request cannot be null");
        }

        MLPredictionRequestDTO requestDTO = buildRequestDTO(request);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<MLPredictionRequestDTO> entity = new HttpEntity<>(requestDTO, headers);

        try {
            log.info("Dispatching severity prediction request for request ID #{} to {}", request.getRequestId(), mlServiceUrl);
            ResponseEntity<MLPredictionResponseDTO> response = restTemplate.postForEntity(
                    mlServiceUrl, entity, MLPredictionResponseDTO.class);

            MLPredictionResponseDTO body = response.getBody();
            if (body == null) {
                log.warn("ML microservice returned empty body for request ID #{}", request.getRequestId());
                return SeverityPredictionResult.failure("Empty response received from ML service");
            }

            String severityStr = body.getSeverity();
            if (severityStr == null || severityStr.trim().isEmpty()) {
                log.warn("ML microservice response missing 'severity' field for request ID #{}", request.getRequestId());
                return SeverityPredictionResult.failure("ML service response missing 'severity' field");
            }

            try {
                Severity severity = Severity.valueOf(severityStr.trim().toUpperCase());
                log.info("ML microservice successfully predicted severity '{}' with confidence {} for request ID #{}",
                        severity, body.getConfidence(), request.getRequestId());
                return SeverityPredictionResult.success(severity, body.getConfidence(), body.getModelVersion());
            } catch (IllegalArgumentException e) {
                log.warn("ML microservice returned unrecognized severity label '{}' for request ID #{}",
                        severityStr, request.getRequestId());
                return SeverityPredictionResult.failure("Unrecognized severity label returned by ML service: " + severityStr);
            }

        } catch (ResourceAccessException e) {
            log.error("ML microservice unreachable or connection timed out for request ID #{}: {}",
                    request.getRequestId(), e.getMessage());
            return SeverityPredictionResult.failure("ML service unreachable or timed out: " + e.getMessage());
        } catch (RestClientResponseException e) {
            log.error("ML microservice returned HTTP error {} for request ID #{}: {}",
                    e.getStatusCode(), request.getRequestId(), e.getResponseBodyAsString());
            return SeverityPredictionResult.failure("ML service returned HTTP error " + e.getStatusCode());
        } catch (Exception e) {
            log.error("Unexpected error during severity prediction for request ID #{}: {}",
                    request.getRequestId(), e.getMessage(), e);
            return SeverityPredictionResult.failure("Error communicating with ML service: " + e.getMessage());
        }
    }

    private MLPredictionRequestDTO buildRequestDTO(EmergencyRequest request) {
        MLPredictionRequestDTO dto = new MLPredictionRequestDTO();
        dto.setPeopleAffected(request.getPeopleAffected());
        dto.setImmediateDanger(request.isImmediateDanger());
        if (request.getRequestType() != null) {
            dto.setRequestType(request.getRequestType().name());
        }
        if (request.getZone() != null) {
            dto.setZoneId(request.getZone().getZoneId());
            dto.setWaterLevel(request.getZone().getWaterLevel());
        }
        if (request instanceof FoodRequest foodReq) {
            dto.setHoursSinceLastMeal(foodReq.getHoursSinceLastMeal());
        }
        return dto;
    }

    public String getMlServiceUrl() {
        return mlServiceUrl;
    }
}
