-- ==============================================================================
-- Flood Rescue & Resource Allocation System - Database Reference Schema (DDL)
-- Generated & Managed by Hibernate ORM (@Entity models)
-- Reference: SRS Section 3.1 (F1-F7, F13-F15), Section 3.2 Persistence, Master Prompt Section 4
-- ==============================================================================

-- 1. Predefined Flood Zones (F1, A1, Master Prompt 4.1)
CREATE TABLE IF NOT EXISTS zones (
    zone_id INT AUTO_INCREMENT PRIMARY KEY,
    zone_name VARCHAR(100) NOT NULL UNIQUE,
    risk_level VARCHAR(20) DEFAULT 'MEDIUM',
    population INT NOT NULL DEFAULT 0,
    water_level DOUBLE NOT NULL DEFAULT 0.0
);

-- 2. Emergency Requests Base and Subtypes Table (Single-Table Inheritance)
CREATE TABLE IF NOT EXISTS emergency_requests (
    request_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    zone_id INT NOT NULL,
    request_type VARCHAR(30) NOT NULL,                  -- MEDICAL, FOOD, WATER, RESCUE, EVACUATION
    people_affected INT NOT NULL DEFAULT 1,
    description TEXT,
    severity VARCHAR(20) DEFAULT NULL,                  -- CRITICAL, HIGH, MEDIUM, LOW (assigned after assessment)
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',          -- NEW, ASSESSED, QUEUED, WAITING_FOR_RESOURCES, etc.
    immediate_danger BOOLEAN NOT NULL DEFAULT FALSE,
    review_required BOOLEAN NOT NULL DEFAULT FALSE,
    contact_name VARCHAR(100),
    contact_phone VARCHAR(20),
    
    -- Subtype-Specific Fields (Master Prompt Section 4.3)
    critical_patients INT DEFAULT NULL,                 -- MedicalRequest
    patients INT DEFAULT NULL,                          -- MedicalRequest (non-critical patients only)
    medical_kits_required INT DEFAULT NULL,             -- MedicalRequest
    medical_condition VARCHAR(255) DEFAULT NULL,        -- MedicalRequest
    food_packets_required INT DEFAULT NULL,             -- FoodRequest
    hours_since_last_meal INT DEFAULT NULL,             -- FoodRequest
    dietary_restrictions VARCHAR(255) DEFAULT NULL,     -- FoodRequest
    water_litres_required DOUBLE DEFAULT NULL,          -- WaterRequest
    people_in_immediate_danger INT DEFAULT NULL,        -- RescueRequest
    access_difficulty VARCHAR(20) DEFAULT NULL,         -- RescueRequest (EASY, DIFFICULT, BLOCKED, UNKNOWN)
    hazard_details VARCHAR(255) DEFAULT NULL,           -- RescueRequest
    children INT DEFAULT NULL,                          -- EvacuationRequest
    elderly INT DEFAULT NULL,                           -- EvacuationRequest
    preferred_destination VARCHAR(255) DEFAULT NULL,    -- EvacuationRequest

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_request_zone FOREIGN KEY (zone_id) REFERENCES zones(zone_id)
);

-- 3. Request Event History Audit Log (F13, F14, U4, Master Prompt 9)
CREATE TABLE IF NOT EXISTS request_history (
    event_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    correlation_id VARCHAR(50) DEFAULT NULL,
    action VARCHAR(50) NOT NULL,                        -- SUBMITTED, ASSESSED, QUEUED, STATUS_UPDATE, OVERRIDE, etc.
    old_status VARCHAR(30),
    new_status VARCHAR(30),
    actor VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    details TEXT,
    event_timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_history_request FOREIGN KEY (request_id) REFERENCES emergency_requests(request_id) ON DELETE CASCADE
);
