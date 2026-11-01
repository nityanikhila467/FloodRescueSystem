# System Assumptions, Mocks, and Known Limitations

This document explicitly catalogues the demo mocks, in-memory repositories, operational assumptions, and open decisions in the Rescue & Evacuation Planning module that will require hand-off to other teammates.

---

## 1. Mock Implementations (`[DEMO DATA]`)

To enable autonomous development and testing before other teammates' modules were built, several external boundaries are currently implemented as mocks:

| Gateway Mock | Purpose & Pre-Loaded Demo State | Teammate Action Required |
| :--- | :--- | :--- |
| [`MockResourceGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockResourceGateway.java) | Simulates watercraft fleet (Zodiac Swift-1, Boston Whaler Rescue-2, SeaArk Pro, Crestliner) and rescue teams (Alpha, Bravo, Charlie). Tracks availability in a concurrent map. | Resource Management teammate must implement a JPA-backed `ResourceGateway` connecting to the real equipment and personnel inventory. |
| [`MockShelterGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockShelterGateway.java) | Simulates 4 shelters (North Civic Arena, Central High School, South Highland Complex, East Bay Center) with capacity tracking, medical facilities, and reservation locks. | Relief Logistics & Shelter Management teammate must replace with real database-backed shelter management. |
| [`MockSpecialCasesGateway`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/mock/MockSpecialCasesGateway.java) | In-memory pub-sub event broadcaster that receives simulation triggers from the UI and notifies registered listeners (`DynamicReplanningService`). | Special Cases teammate must replace with real event feeds (e.g., IoT river gauge telemetry, GIS flood model alerts, Kafka/RabbitMQ message queues). |

---

## 2. In-Memory Persistence Repositories

The Rescue module's internal domain entities are currently stored in thread-safe in-memory repositories:

* [`InMemoryRescuePlanRepository`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/repository/InMemoryRescuePlanRepository.java): Stores candidate, approved, and expired `RescuePlan` entities.
* [`InMemoryRescueAssessmentRepository`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/repository/InMemoryRescueAssessmentRepository.java): Stores versioned append-only `RescueAssessment` records.
* [`InMemoryRescueMissionRepository`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/repository/InMemoryRescueMissionRepository.java): Stores active and completed `RescueMission` entities.
* [`InMemoryEvacuationRecordRepository`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/repository/InMemoryEvacuationRecordRepository.java): Stores individual delivery trip records.

### Limitation:
* All rescue plans, missions, and delivery records reside in JVM memory and are reset when the application restarts.
* *(Note: Person 1's `EmergencyRequest` and `RequestEvent` audit logs are stored in the Spring Data JPA H2 database, which remains persisted across the session).*

---

## 3. Modeling Assumptions

1. **Waterway Topology**:
   * [`DijkstraRoutePlanner`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/optimization/DijkstraRoutePlanner.java) models an unweighted/distance-weighted bidirectional waterway graph with 7 fixed nodes (`HQ_STAGING`, `ZONE_1`, `ZONE_2`, `ZONE_3`, `ZONE_4`, `SHELTER-1`, `SHELTER-2`, `SHELTER-3`) and 12 predefined edges.
   * *Assumption*: Real flood environments require dynamic polygonal GIS mesh routing with variable water depth and surface current velocity vectors.
2. **Turnaround & Speed Buffers**:
   * Multi-trip transit times assume a static 10-minute turnaround buffer between sequential trips and uniform boat cruising speeds regardless of passenger payload.
3. **UI Active Mission Workspace**:
   * The web UI workspace displays and tracks the most recent active field mission. While the backend supports concurrent multi-mission execution across different requests, the single-page demo UI workspace focuses the operator on one mission at a time.

---

## 4. Open Decisions for Future Sprints / Teammates

1. **Database Schema & ORM Migration**:
   * Design and run Liquibase / Flyway migration scripts to map `RescuePlan`, `RescueMission`, `RescueAssessment`, and `EvacuationRecord` to PostgreSQL / MySQL relational tables.
2. **Distributed Locks**:
   * In a multi-operator environment with multiple concurrent dispatchers, two-phase asset reservation (`reserveResources`) currently uses Java `synchronized` blocks. This must be upgraded to database row locks (`SELECT ... FOR UPDATE`) or distributed Redis locks.
3. **Live GPS / Telematics Integration**:
   * Field mission milestone progression (`Dispatched` $\rightarrow$ `Arrived` $\rightarrow$ `Evacuation Started`) is currently manual operator clicks. If field units carry mobile tablets or transponders, geofencing webhooks should auto-advance milestones.

