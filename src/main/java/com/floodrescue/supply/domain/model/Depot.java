package com.floodrescue.supply.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.floodrescue.model.Zone;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Relief Supply Depot / Central Warehouse JPA Entity.
 * Represents a humanitarian distribution hub storing food, potable water, and medical kits.
 */
@Entity
@Table(name = "depots")
public class Depot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "depot_id")
    private Long depotId;

    @Column(name = "depot_name", nullable = false, length = 100)
    private String depotName;

    @Column(name = "address", length = 255)
    private String address;

    /**
     * Optional reference to canonical Person 1 Zone if the depot is located in a monitored zone.
     * Non-cascading to protect Person 1's Zone entity.
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "zone_id", nullable = true)
    private Zone zone;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "depot", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private final List<DepotInventory> inventories = new ArrayList<>();

    public Depot() {
    }

    public Depot(String depotName, String address, Zone zone, boolean active) {
        setDepotName(depotName);
        this.address = address;
        this.zone = zone;
        this.active = active;
    }

    public Depot(Long depotId, String depotName, String address, Zone zone, boolean active) {
        this.depotId = depotId;
        setDepotName(depotName);
        this.address = address;
        this.zone = zone;
        this.active = active;
    }

    public void addInventory(DepotInventory inventory) {
        if (inventory == null) {
            throw new IllegalArgumentException("Inventory item cannot be null");
        }
        if (!this.inventories.contains(inventory)) {
            this.inventories.add(inventory);
            if (inventory.getDepot() != this) {
                inventory.setDepot(this);
            }
        }
    }

    public void removeInventory(DepotInventory inventory) {
        if (inventory != null && this.inventories.remove(inventory)) {
            if (inventory.getDepot() == this) {
                inventory.setDepot(null);
            }
        }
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
        if (depotName == null || depotName.trim().isEmpty()) {
            throw new IllegalArgumentException("Depot name cannot be null or empty");
        }
        this.depotName = depotName.trim();
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Zone getZone() {
        return zone;
    }

    public void setZone(Zone zone) {
        this.zone = zone;
    }

    public Integer getZoneId() {
        return zone != null ? zone.getZoneId() : null;
    }

    public String getZoneName() {
        return zone != null ? zone.getZoneName() : null;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<DepotInventory> getInventories() {
        return Collections.unmodifiableList(inventories);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Depot depot)) return false;
        Long myId = getDepotId();
        Long otherId = depot.getDepotId();
        if (myId != null && otherId != null) {
            return Objects.equals(myId, otherId);
        }
        return Objects.equals(getDepotName(), depot.getDepotName());
    }

    @Override
    public int hashCode() {
        Long myId = getDepotId();
        return myId != null ? Objects.hash(myId) : Objects.hash(getDepotName());
    }

    @Override
    public String toString() {
        return "Depot{" +
                "depotId=" + depotId +
                ", depotName='" + depotName + '\'' +
                ", address='" + address + '\'' +
                ", zone=" + (zone != null ? zone.getZoneName() : "External") +
                ", active=" + active +
                '}';
    }
}

