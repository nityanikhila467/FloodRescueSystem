-- ==============================================================================
-- Preview-Only Seed Data: Initial Relief Supply Depots & Inventory
-- Strictly active in preview profile (application-preview.properties)
-- ==============================================================================

-- 1. Initial Relief Supply Depots
-- Depot 1 located in Zone A
INSERT INTO depots (depot_name, address, zone_id, active)
SELECT 'Depot 1', '100 North Relief Way, Zone A', z.zone_id, true
FROM zones z WHERE z.zone_name = 'Zone A'
AND NOT EXISTS (SELECT 1 FROM depots WHERE depot_name = 'Depot 1');

-- Depot 2 located in Zone D
INSERT INTO depots (depot_name, address, zone_id, active)
SELECT 'Depot 2', '400 Highland Logistics Blvd, Zone D', z.zone_id, true
FROM zones z WHERE z.zone_name = 'Zone D'
AND NOT EXISTS (SELECT 1 FROM depots WHERE depot_name = 'Depot 2');

-- 2. Initial Stock for Depot 1 (Zone A)
INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'FOOD_RATIONS', 500.0, 0.0, 'packets', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 1'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'FOOD_RATIONS');

INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'POTABLE_WATER', 1000.0, 0.0, 'litres', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 1'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'POTABLE_WATER');

INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'MEDICAL_KIT', 150.0, 0.0, 'kits', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 1'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'MEDICAL_KIT');

-- 3. Initial Stock for Depot 2 (Zone D)
INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'FOOD_RATIONS', 400.0, 0.0, 'packets', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 2'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'FOOD_RATIONS');

INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'POTABLE_WATER', 800.0, 0.0, 'litres', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 2'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'POTABLE_WATER');

INSERT INTO depot_inventory (depot_id, supply_item_type, available_quantity, reserved_quantity, unit, last_updated)
SELECT d.depot_id, 'MEDICAL_KIT', 100.0, 0.0, 'kits', CURRENT_TIMESTAMP
FROM depots d WHERE d.depot_name = 'Depot 2'
AND NOT EXISTS (SELECT 1 FROM depot_inventory di WHERE di.depot_id = d.depot_id AND di.supply_item_type = 'MEDICAL_KIT');

-- 4. Shared Fleet [DEMO DATA] Boats
INSERT INTO delivery_vehicles (registration_number, vehicle_name, vehicle_type, passenger_capacity, draft_depth_meters, swift_water_capable, max_cargo_weight_kg, max_cargo_volume_m3, available, active, description)
SELECT 'BOAT-01', '[DEMO DATA] Zodiac Swift-1', 'BOAT', 6, 0.3, true, 600.0, 3.0, true, true, '[DEMO DATA] Zodiac Swift-1 inflatable rescue boat'
WHERE NOT EXISTS (SELECT 1 FROM delivery_vehicles WHERE registration_number = 'BOAT-01');

INSERT INTO delivery_vehicles (registration_number, vehicle_name, vehicle_type, passenger_capacity, draft_depth_meters, swift_water_capable, max_cargo_weight_kg, max_cargo_volume_m3, available, active, description)
SELECT 'BOAT-02', '[DEMO DATA] Rescue RIB-Alpha', 'BOAT', 14, 0.5, true, 1200.0, 5.0, true, true, '[DEMO DATA] Rescue RIB-Alpha rigid-hulled inflatable boat'
WHERE NOT EXISTS (SELECT 1 FROM delivery_vehicles WHERE registration_number = 'BOAT-02');

INSERT INTO delivery_vehicles (registration_number, vehicle_name, vehicle_type, passenger_capacity, draft_depth_meters, swift_water_capable, max_cargo_weight_kg, max_cargo_volume_m3, available, active, description)
SELECT 'BOAT-03', '[DEMO DATA] Flood Flat-Bottom 1', 'BOAT', 22, 0.4, false, 2000.0, 8.0, true, true, '[DEMO DATA] Flood Flat-Bottom 1 aluminum boat'
WHERE NOT EXISTS (SELECT 1 FROM delivery_vehicles WHERE registration_number = 'BOAT-03');

INSERT INTO delivery_vehicles (registration_number, vehicle_name, vehicle_type, passenger_capacity, draft_depth_meters, swift_water_capable, max_cargo_weight_kg, max_cargo_volume_m3, available, active, description)
SELECT 'BOAT-04', '[DEMO DATA] Evacuation Barge Atlas', 'BOAT', 35, 0.7, false, 4000.0, 15.0, true, true, '[DEMO DATA] Evacuation Barge Atlas heavy transport barge'
WHERE NOT EXISTS (SELECT 1 FROM delivery_vehicles WHERE registration_number = 'BOAT-04');

