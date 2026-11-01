# Rescue & Evacuation Integration Contracts

This document outlines the six gateway interfaces that establish technology-neutral integration boundaries between the Rescue & Evacuation module and other teammates' modules.

---

## 1. RequestGateway (Emergency Reporting Module — Person 1)

* **Current Implementation**: [`EmergencyRequestGatewayAdapter`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/impl/EmergencyRequestGatewayAdapter.java) (Real Adapter, not a mock).
* **Owner**: Emergency Reporting & Response Teammate (Person 1).

### Methods:
* `Optional<EmergencyRequest> getRequestById(Long requestId)`: Fetches an emergency request.
* `List<EmergencyRequest> getQueuedTacticalRequests()`: Returns requests of type `RESCUE` or `EVACUATION` currently in `QUEUED` status.
* `List<EmergencyRequest> getAllTacticalRequests()`: Returns tactical requests across all statuses for dashboard display.
* `boolean transitionRequestStatus(Long requestId, RequestStatus newStatus, String actor, String reason)`: Performs safe status transition, updates Person 1's `PriorityManager` (removes from priority queue upon leaving `QUEUED`), and writes a `RequestEvent` audit log.
* `void reportEvacuationOutcome(Long requestId, int peopleDelivered, int peopleRemaining, String details)`: Emits an audit event (`EVACUATION_PROGRESS`) documenting people delivered and remaining.

### Teammate Replacement Requirements:
* Already fully integrated with Person 1's real JPA `EmergencyRequestRepository`, `HistoryRepository`, and `PriorityManager`. No mock replacement needed.

---

## 2. ResourceGateway (Resource Management Module)

* **Current Implementation**: [`MockResourceGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockResourceGateway.java) (`[DEMO DATA]`).
* **Owner**: Resource Management & Allocation Teammate.

### Methods:
* `List<BoatResource> getAllBoats()`: Queries all registered watercraft.
* `List<BoatResource> getAvailableBoats()`: Queries unallocated boats.
* `Optional<BoatResource> getBoatById(String boatId)`: Looks up a boat by ID.
* `List<RescueTeamResource> getAllTeams()`: Queries all rescue crews.
* `List<RescueTeamResource> getAvailableTeams()`: Queries available crews.
* `Optional<RescueTeamResource> getTeamById(String teamId)`: Looks up a crew by ID.
* `boolean checkAvailability(String boatId, String teamId)`: Verifies both assets are available.
* `boolean reserveResources(String planId, String boatId, String teamId)`: Atomically locks boat and crew to prevent double-booking.
* `void releaseResources(String planId, String boatId, String teamId)`: Unlocks assets upon mission completion, cancellation, or plan expiration.

### What is Mocked:
* Pre-loaded in-memory boats (Zodiac Swift-1 [16 cap], Boston Whaler Rescue-2 [12 cap], SeaArk Inundation Pro [16 cap], Crestliner Flood-4 [8 cap]) and teams (Team Alpha [Swift Water], Team Bravo [Medical Triage], Team Charlie [Logistics]).

### Teammate Replacement Requirements:
1. Create a class `ResourceGatewayAdapter implements ResourceGateway`.
2. Connect to the real inventory database / JPA repositories for vehicle and personnel assets.
3. Implement transactional locking (`reserveResources`) with optimistic/pessimistic DB locks so two dispatchers cannot book the same boat or crew simultaneously.

---

## 3. ShelterGateway (Shelter & Relief Logistics Module)

* **Current Implementation**: [`MockShelterGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockShelterGateway.java) (`[DEMO DATA]`).
* **Owner**: Relief Logistics & Shelter Management Teammate.

### Methods:
* `List<Shelter> getAllShelters()`: Lists all monitored evacuation shelters.
* `List<Shelter> getAvailableShelters(int requiredCapacity, boolean requireMedicalSupport)`: Filters shelters that are open, have capacity, and match medical requirements.
* `Optional<Shelter> getShelterById(String shelterId)`: Looks up a shelter by ID.
* `boolean reserveShelterCapacity(String shelterId, int count)`: Reserves capacity spots during plan approval.
* `void releaseShelterCapacity(String shelterId, int count)`: Releases reserved spots if a mission is cancelled, re-routed, or plan expired.
* `void admitEvacuees(String shelterId, int count)`: Converts reservations to actual admitted occupancy when a trip arrives.

### What is Mocked:
* Four in-memory shelters (`SHELTER-1` North Civic Arena [150 cap], `SHELTER-2` Central High School [200 cap], `SHELTER-3` South Highland Complex [100 cap], `SHELTER-4` East Bay Center [80 cap]).

### Teammate Replacement Requirements:
1. Create a class `ShelterGatewayAdapter implements ShelterGateway`.
2. Map to the real Shelter entity/table.
3. Ensure atomic capacity reservation to avoid exceeding physical shelter limits.

---

## 4. MissionGateway (Field Mission Tracking Module)

* **Current Implementation**: [`InMemoryMissionGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/InMemoryMissionGateway.java).
* **Owner**: Shared / Field Operations Teammate.

### Methods:
* `RescueMission createMission(RescuePlan approvedPlan)`: Instantiates and stores a new field mission linked to the approved plan and request ID.
* `Optional<RescueMission> getMissionById(String missionId)`: Looks up a mission by ID.
* `List<RescueMission> getMissionsByRequestId(Long requestId)`: Retrieves all missions linked to a specific emergency request.
* `List<RescueMission> getActiveMissions()`: Lists all missions in non-terminal states (`DISPATCHED`, `IN_PROGRESS`, `BLOCKED`).
* `RescueMission saveMission(RescueMission mission)`: Persists state and milestone changes.

### What is Mocked:
* In-memory concurrent hash map repository storing `RescueMission` domain entities.

### Teammate Replacement Requirements:
1. Provide a persistent database-backed JPA entity and repository for missions and telemetry logs.
2. If mobile apps or radio telemetry are used by field responders, emit WebSocket or webhook events on stage progression.

---

## 5. SpecialCasesGateway (Special Cases & Environmental Monitoring Module)

* **Current Implementation**: [`MockSpecialCasesGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockSpecialCasesGateway.java).
* **Owner**: Special Cases Teammate.

### Methods:
* `void registerListener(Consumer<ReplanningEvent> listener)`: Registers subscribers (such as `DynamicReplanningServiceImpl`) to receive live alerts.
* `void publishEvent(ReplanningEvent event)`: Broadcasts a condition alert (`ROUTE_BLOCKED`, `SHELTER_CLOSED_OR_FULL`, `RESOURCE_FAILED_OR_LOST`).
* `List<ReplanningEvent> getRecentEvents()`: Returns historical alerts for audit inspection.

### What is Mocked:
* In-memory pub-sub list where events are dispatched via simulation buttons in the UI.

### Teammate Replacement Requirements:
1. Connect to live IoT environmental sensors, weather APIs, or operator override feeds.
2. Publish `ReplanningEvent` objects when GIS flood models detect submerged roads or debris surges.

---

## 6. RoutePlanner (Delivery Route & Navigational Optimisation Module)

* **Current Implementation**: [`DijkstraRoutePlanner`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/optimization/DijkstraRoutePlanner.java) (Real routing algorithm on a demo waterway graph topology).
* **Owner**: Delivery Route Optimisation Teammate.

### Methods:
* `RouteSummary calculateRoute(int originZoneId, String destinationShelterId, Set<String> blockedEdges)`: Runs Dijkstra shortest-path algorithm across navigable water edges, completely pruning edges in `blockedEdges`. Returns distance (km), estimated time (min), and waypoint path.

### What is Mocked:
* The water graph topology is currently hardcoded with 7 nodes (`HQ_STAGING`, `ZONE_1`, `ZONE_2`, `ZONE_3`, `ZONE_4`, `SHELTER-1`, `SHELTER-2`, `SHELTER-3`) and 12 bidirectional edges.

### Teammate Replacement Requirements:
1. Replace hardcoded graph with real geospatial GIS shapefiles, river depth contours, and street network inundation maps.
2. Ingest live water current speed (m/s) to dynamically adjust edge travel times against watercraft speed capabilities.

