package com.floodrescue.supply.domain.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * Relief Supply Item Types supported by Person 3.
 * Represents distinct humanitarian relief categories with authoritative measurement units.
 */
public enum SupplyItemType {
    FOOD_RATIONS("packets"),
    POTABLE_WATER("litres"),
    MEDICAL_KIT("kits");

    private final String defaultUnit;

    SupplyItemType(String defaultUnit) {
        this.defaultUnit = defaultUnit;
    }

    public String getDefaultUnit() {
        return defaultUnit;
    }

    @JsonCreator
    public static SupplyItemType fromString(String value) {
        if (value == null) return null;
        String clean = value.trim().toUpperCase();
        if ("MEDICAL_KITS".equals(clean) || "MEDICAL_KIT".equals(clean) || "MEDICAL".equals(clean) || "KITS".equals(clean)) {
            return MEDICAL_KIT;
        }
        if ("FOOD_RATIONS".equals(clean) || "FOOD".equals(clean) || "RATIONS".equals(clean)) {
            return FOOD_RATIONS;
        }
        if ("POTABLE_WATER".equals(clean) || "WATER".equals(clean) || "DRINKING_WATER".equals(clean)) {
            return POTABLE_WATER;
        }
        return SupplyItemType.valueOf(clean);
    }
}

