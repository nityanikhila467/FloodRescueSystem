package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.model.Depot;

import java.util.ArrayList;
import java.util.List;

/**
 * Response DTO representing a registered relief supply depot with its inventory stock breakdown.
 */
public class DepotResponseDTO {

    private Long depotId;
    private String depotName;
    private String address;
    private Integer zoneId;
    private String zoneName;
    private boolean active;
    private List<DepotInventoryResponseDTO> inventories = new ArrayList<>();

    public DepotResponseDTO() {
    }

    public DepotResponseDTO(Long depotId, String depotName, String address,
                            Integer zoneId, String zoneName, boolean active,
                            List<DepotInventoryResponseDTO> inventories) {
        this.depotId = depotId;
        this.depotName = depotName;
        this.address = address;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.active = active;
        this.inventories = inventories != null ? inventories : new ArrayList<>();
    }

    public static DepotResponseDTO fromEntity(Depot entity, List<DepotInventoryResponseDTO> inventories) {
        if (entity == null) return null;
        Integer zoneId = entity.getZone() != null ? entity.getZone().getZoneId() : null;
        String zoneName = entity.getZone() != null ? entity.getZone().getZoneName() : null;
        return new DepotResponseDTO(
                entity.getDepotId(),
                entity.getDepotName(),
                entity.getAddress(),
                zoneId,
                zoneName,
                entity.isActive(),
                inventories
        );
    }

    public Long getDepotId() {
        return depotId;
    }

    public void setDepotId(Long depotId) {
        this.depotId = depotId;
    }

    public String getDepotName() {
        return depotName;
    }

    public void setDepotName(String depotName) {
        this.depotName = depotName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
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

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<DepotInventoryResponseDTO> getInventories() {
        return inventories;
    }

    public void setInventories(List<DepotInventoryResponseDTO> inventories) {
        this.inventories = inventories != null ? inventories : new ArrayList<>();
    }
}

