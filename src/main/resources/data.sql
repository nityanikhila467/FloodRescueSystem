-- ==============================================================================
-- Flood Rescue & Resource Allocation System - Seed Data
-- Predefined Flood Zones (Zone A, Zone B, Zone C, Zone D)
-- ==============================================================================

-- Update legacy demonstration zone names if present (ensures MySQL compatibility without duplicating records)
UPDATE zones SET zone_name = 'Zone A' WHERE zone_name = 'Demonstration Zone 1 - Riverbank Lowlands' OR zone_name = 'Zone 1';
UPDATE zones SET zone_name = 'Zone B' WHERE zone_name = 'Demonstration Zone 2 - Downtown Center' OR zone_name = 'Zone 2';
UPDATE zones SET zone_name = 'Zone C' WHERE zone_name = 'Demonstration Zone 3 - East Coastal Basin' OR zone_name = 'Zone 3';
UPDATE zones SET zone_name = 'Zone D' WHERE zone_name = 'Demonstration Zone 4 - West Highland Ridge' OR zone_name = 'Zone 4';

-- Insert Zone A through Zone D if they do not exist
INSERT INTO zones (zone_name, risk_level, population, water_level) 
SELECT 'Zone A', 'HIGH', 12500, 2.8
WHERE NOT EXISTS (SELECT 1 FROM zones WHERE zone_name = 'Zone A');

INSERT INTO zones (zone_name, risk_level, population, water_level) 
SELECT 'Zone B', 'MEDIUM', 45000, 1.2
WHERE NOT EXISTS (SELECT 1 FROM zones WHERE zone_name = 'Zone B');

INSERT INTO zones (zone_name, risk_level, population, water_level) 
SELECT 'Zone C', 'CRITICAL', 18000, 3.5
WHERE NOT EXISTS (SELECT 1 FROM zones WHERE zone_name = 'Zone C');

INSERT INTO zones (zone_name, risk_level, population, water_level) 
SELECT 'Zone D', 'LOW', 8500, 0.3
WHERE NOT EXISTS (SELECT 1 FROM zones WHERE zone_name = 'Zone D');
