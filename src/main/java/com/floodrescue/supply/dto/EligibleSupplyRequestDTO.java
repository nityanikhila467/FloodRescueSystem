package com.floodrescue.supply.dto;

import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.supply.domain.enums.SupplyItemType;

import java.time.LocalDateTime;

/**
 * Read-only DTO representing an eligible emergency supply request for logistics planning.
 * Preserves the canonical request ID, zone, type, severity, and original demand,
 * while augmenting with delivery progress and depot inventory availability.
 */
public class EligibleSupplyRequestDTO {

    private Long requestId;
    private String correlationId;
    private Integer zoneId;
    private String zoneName;
    private RequestType requestType;
    private SupplyItemType supplyItemType;
    private Severity severity;
    private RequestStatus status;
    private double originalRequiredQuantity;
    private double deliveredQuantity;
    private double remainingDemand;
    private double availableDepotStock;
    private boolean hasSufficientStock;
    private String unit;
    private LocalDateTime createdAt;
    private String description;

    public EligibleSupplyRequestDTO() {
    }

    public EligibleSupplyRequestDTO(Long requestId, String correlationId, Integer zoneId, String zoneName,
                                   RequestType requestType, SupplyItemType supplyItemType, Severity severity,
                                   RequestStatus status, double originalRequiredQuantity, double deliveredQuantity,
                                   double remainingDemand, double availableDepotStock, boolean hasSufficientStock,
                                   String unit, LocalDateTime createdAt, String description) {
        this.requestId = requestId;
        this.correlationId = correlationId;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.requestType = requestType;
        this.supplyItemType = supplyItemType;
        this.severity = severity;
        this.status = status;
        this.originalRequiredQuantity = originalRequiredQuantity;
        this.deliveredQuantity = deliveredQuantity;
        this.remainingDemand = remainingDemand;
        this.availableDepotStock = availableDepotStock;
        this.hasSufficientStock = hasSufficientStock;
        this.unit = unit;
        this.createdAt = createdAt;
        this.description = description;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public RequestType getRequestType() {
        return requestType;
    }

    public void setRequestType(RequestType requestType) {
        this.requestType = requestType;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        this.supplyItemType = supplyItemType;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public double getOriginalRequiredQuantity() {
        return originalRequiredQuantity;
    }

    public void setOriginalRequiredQuantity(double originalRequiredQuantity) {
        this.originalRequiredQuantity = originalRequiredQuantity;
    }

    public double getDeliveredQuantity() {
        return deliveredQuantity;
    }

    public void setDeliveredQuantity(double deliveredQuantity) {
        this.deliveredQuantity = deliveredQuantity;
    }

    public double getRemainingDemand() {
        return remainingDemand;
    }

    public void setRemainingDemand(double remainingDemand) {
        this.remainingDemand = remainingDemand;
    }

    public double getAvailableDepotStock() {
        return availableDepotStock;
    }

    public void setAvailableDepotStock(double availableDepotStock) {
        this.availableDepotStock = availableDepotStock;
    }

    public boolean isHasSufficientStock() {
        return hasSufficientStock;
    }

    public void setHasSufficientStock(boolean hasSufficientStock) {
        this.hasSufficientStock = hasSufficientStock;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}

