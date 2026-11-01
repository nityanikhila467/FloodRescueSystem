# Person 4: Special Cases & Dynamic Operations

**Flood Rescue & Resource Allocation System**  
**Module Specification, Architecture, and Integration Documentation**  
**Author / Lead:** Person 4 (Dynamic Operations & Incident Coordination)  
**Package:** `com.floodrescue.dynamic`  

---

## Table of Contents
1. [Overview & Role Purpose](#1-overview--role-purpose)
2. [Module Architecture & Class Diagram](#2-module-architecture--class-diagram)
3. [Sequence Diagrams](#3-sequence-diagrams)
   - [3.1 Condition Ingestion & Anomaly Detection](#31-condition-ingestion--anomaly-detection)
   - [3.2 Officer Recommendation Decision Workflow](#32-officer-recommendation-decision-workflow)
   - [3.3 Cross-Module Coordination & Implementation Verification](#33-cross-module-coordination--implementation-verification)
4. [Activity Diagram: Dynamic Operations Lifecycle](#4-activity-diagram-dynamic-operations-lifecycle)
5. [Active Mission Route Topological Schematic](#5-active-mission-route-topological-schematic)
6. [Complete REST API Specification](#6-complete-rest-api-specification)
7. [Database Schema & JPA Entity Model](#7-database-schema--jpa-entity-model)
8. [Ownership Boundaries & Integration Contracts](#8-ownership-boundaries--integration-contracts)
9. [Technical Limitations & Boundary Disclosure](#9-technical-limitations--boundary-disclosure)
10. [Verification, Testing, and Run Instructions](#10-verification-testing-and-run-instructions)

---

## 1. Overview & Role Purpose

Person 4 (*Special Cases & Dynamic Disaster Operations*) serves as the **tactical command bridge and real-time coordination engine** for the Flood Rescue & Resource Allocation System. 

During an active flood emergency, hydrological and overland terrain conditions change rapidly: river basins crest, levee walls overtop, waterway corridors become obstructed by debris, and access roads are submerged. Person 4 continuously correlates multi-domain operational intelligence, detects acute anomalies across ongoing field operations, generates actionable recommendations for tactical duty officers, and dispatches verified interventions across teammate-owned modules:
- **Person 1 (Emergency Reporting & Priority Queue):** Ingests citizen requests, manages canonical priority scores, and coordinates emergency alerts.
- **Person 2 (Rescue Operations & Waterway Routing):** Orchestrates watercraft rescue missions, evacuation plans, and dynamic waterway Dijkstra rerouting.
- **Person 3 (Supplies Logistics & Road Routing):** Manages depot inventories, vehicle relief fleet, and overland road networks.

### Core Architectural Mandates
1. **Absolute Ownership Boundary Respect:** Person 4 never directly mutates requests, severity tiers, priority queues, mission ledgers, or depot inventory owned by Person 1, 2, or 3. All operational changes are mediated via explicit recommendations and documented module interfaces.
2. **Strict 6-State Officer Governance:** Acceptance does **not** mean implementation. Operational recommendations follow:  
   `PENDING_REVIEW` $\rightarrow$ `ACCEPTED` $\rightarrow$ `IMPLEMENTATION_PENDING` $\rightarrow$ `IMPLEMENTED` (or `IMPLEMENTATION_FAILED`, `REJECTED`).
3. **Truthful Operational Visualization:** Rather than simulating synthetic or fabricated GPS lat/long telemetry, Person 4 visualizes active missions on a topological schematic network canvas representing genuine flood zones, staging bases, depots, and evacuation shelters.

---

## 2. Module Architecture & Class Diagram

The following Mermaid class diagram illustrates the Person 4 domain model, service layer, repository interfaces, and integration adapters:

```mermaid
classDiagram
    direction TB

    class DynamicOperationsController {
        -RecommendationEngineService recommendationEngine
        -DynamicConditionService conditionService
        -ActiveRouteAggregatorService routeAggregator
        +getDynamicSummary() ResponseEntity~DynamicOperationsSummaryDTO~
        +simulateCondition(SimulateConditionEventDTO) ResponseEntity~ConditionAnomalyReportDTO~
        +getActiveAlerts() ResponseEntity~List~SpecialCaseAlertDTO~~
        +getRecommendations(RecommendationState) ResponseEntity~List~OperationalRecommendationDTO~~
        +acceptRecommendation(Long, RecommendationDecisionRequestDTO) ResponseEntity~OperationalRecommendationDTO~
        +rejectRecommendation(Long, RecommendationDecisionRequestDTO) ResponseEntity~OperationalRecommendationDTO~
        +getActiveRoutes() ResponseEntity~List~ActiveRouteSummaryDTO~~
        +getAuditLog() ResponseEntity~List~DynamicOperationalEvent~~
    }

    class DynamicConditionService {
        <<interface>>
        +ingestSimulatedCondition(SimulateConditionEventDTO) ConditionAnomalyReportDTO
        +detectActiveAnomalies() List~SpecialCaseAlertDTO~
    }

    class DynamicConditionServiceImpl {
        -EmergencyRequestRepository requestRepo
        -ZoneRepository zoneRepo
        -RescueMissionRepository rescueMissionRepo
        -DeliveryMissionRepository deliveryMissionRepo
        -DynamicOperationalEventRepository eventRepo
        -RecommendationEngineService recommendationEngine
    }

    class RecommendationEngineService {
        <<interface>>
        +createRecommendation(...) OperationalRecommendation
        +acceptRecommendation(Long, String, String) OperationalRecommendation
        +rejectRecommendation(Long, String, String) OperationalRecommendation
        +getRecommendationsByState(RecommendationState) List~OperationalRecommendationDTO~
        +getAllRecommendations() List~OperationalRecommendationDTO~
    }

    class RecommendationEngineServiceImpl {
        -OperationalRecommendationRepository recommendationRepo
        -DynamicOperationalEventRepository eventRepo
        -CrossModuleDispatchService dispatchService
    }

    class CrossModuleDispatchService {
        <<interface>>
        +dispatchRecommendation(OperationalRecommendation) DispatchOutcome
    }

    class CrossModuleDispatchServiceImpl {
        -DynamicReplanningService dynamicReplanningService
        -RoadNetworkService roadNetworkService
        +dispatch(OperationalRecommendation) DispatchOutcome
    }

    class ActiveRouteAggregatorService {
        <<interface>>
        +getAllActiveRoutes() List~ActiveRouteSummaryDTO~
    }

    class ActiveRouteAggregatorServiceImpl {
        -RescueMissionRepository rescueMissionRepo
        -DeliveryMissionRepository deliveryMissionRepo
        -DynamicReplanningService dynamicReplanningService
        -RoadNetwork roadNetwork
    }

    class OperationalRecommendation {
        -Long id
        -String referenceCode
        -String correlationId
        -TargetModule targetModule
        -RecommendationState state
        -AlertSeverity severity
        -String actionType
        -String targetEntityId
        -String summary
        -String proposedAction
        -String triggerCondition
        -Instant recommendedAt
        -Instant decidedAt
        -String decidedBy
        -String decisionNotes
        -Instant implementedAt
        -String implementationOutcome
        +accept(String, String) void
        +reject(String, String) void
        +markImplementationPending() void
        +markImplemented(String) void
        +markImplementationFailed(String) void
    }

    class DynamicOperationalEvent {
        -Long id
        -String correlationId
        -TargetModule targetModule
        -String eventType
        -String actor
        -String details
        -String recommendationRefCode
        -Instant timestamp
    }

    DynamicOperationsController --> DynamicConditionService
    DynamicOperationsController --> RecommendationEngineService
    DynamicOperationsController --> ActiveRouteAggregatorService
    DynamicConditionServiceImpl ..|> DynamicConditionService
    RecommendationEngineServiceImpl ..|> RecommendationEngineService
    CrossModuleDispatchServiceImpl ..|> CrossModuleDispatchService
    ActiveRouteAggregatorServiceImpl ..|> ActiveRouteAggregatorService
    RecommendationEngineServiceImpl --> CrossModuleDispatchService
    RecommendationEngineServiceImpl --> OperationalRecommendation
    RecommendationEngineServiceImpl --> DynamicOperationalEvent
    DynamicConditionServiceImpl --> DynamicOperationalEvent
```

---

## 3. Sequence Diagrams

### 3.1 Condition Ingestion & Anomaly Detection

Shows how simulated condition events (`[OPERATOR SIMULATION]`) enter Person 4, generate correlation tracking, scan authoritative cross-module data, and yield candidate recommendations:

```mermaid
sequenceDiagram
    autonumber
    actor Officer as Tactical Duty Officer
    participant Controller as DynamicOperationsController
    participant ConditionSvc as DynamicConditionServiceImpl
    participant AuditRepo as DynamicOperationalEventRepository
    participant P1Repo as EmergencyRequestRepository
    participant P2Repo as RescueMissionRepository
    participant P3Repo as DeliveryMissionRepository
    participant RecEngine as RecommendationEngineService

    Officer->>Controller: POST /api/dynamic-operations/simulate-condition (event DTO)
    Controller->>ConditionSvc: ingestSimulatedCondition(dto)
    ConditionSvc->>ConditionSvc: Validate zone, nodes, & severity
    ConditionSvc->>ConditionSvc: Generate UUID correlationId
    ConditionSvc->>AuditRepo: Save DynamicOperationalEvent (CONDITION_SIMULATED)
    
    par Cross-Module Scan
        ConditionSvc->>P1Repo: Scan requests in target flood zone & ML review backlog
        ConditionSvc->>P2Repo: Scan active watercraft rescue missions along waterway
        ConditionSvc->>P3Repo: Scan active overland delivery missions along road
    end

    ConditionSvc->>RecEngine: createRecommendation(TargetModule, Summary, Action, CorrelationId)
    RecEngine-->>ConditionSvc: OperationalRecommendation (PENDING_REVIEW)
    ConditionSvc-->>Controller: ConditionAnomalyReportDTO
    Controller-->>Officer: 200 OK (Report with Correlation ID & Recommendations)
```

---

### 3.2 Officer Recommendation Decision Workflow

Illustrates the strict 6-state governance workflow where an officer decision transitions a recommendation and initiates module dispatch:

```mermaid
sequenceDiagram
    autonumber
    actor Officer as Disaster Operations Officer
    participant Controller as DynamicOperationsController
    participant RecEngine as RecommendationEngineServiceImpl
    participant RecRepo as OperationalRecommendationRepository
    participant AuditRepo as DynamicOperationalEventRepository
    participant DispatchSvc as CrossModuleDispatchService

    alt Accept Recommendation
        Officer->>Controller: POST /api/dynamic-operations/recommendations/{id}/accept
        Controller->>RecEngine: acceptRecommendation(id, officerName, notes)
        RecEngine->>RecRepo: findById(id)
        RecEngine->>RecEngine: rec.accept(officerName, notes) [ACCEPTED]
        RecEngine->>RecEngine: rec.markImplementationPending() [IMPLEMENTATION_PENDING]
        RecEngine->>RecRepo: save(rec)
        RecEngine->>AuditRepo: Save Event (RECOMMENDATION_ACCEPTED)
        RecEngine->>DispatchSvc: dispatchRecommendation(rec)
        
        alt Dispatch Success
            DispatchSvc-->>RecEngine: DispatchOutcome(SUCCESS, details)
            RecEngine->>RecEngine: rec.markImplemented(details) [IMPLEMENTED]
            RecEngine->>RecRepo: save(rec)
            RecEngine->>AuditRepo: Save Event (IMPLEMENTATION_CONFIRMED)
        else Dispatch Failure
            DispatchSvc-->>RecEngine: DispatchOutcome(FAILURE, errDetails)
            RecEngine->>RecEngine: rec.markImplementationFailed(errDetails) [IMPLEMENTATION_FAILED]
            RecEngine->>RecRepo: save(rec)
            RecEngine->>AuditRepo: Save Event (IMPLEMENTATION_REJECTED_OR_FAILED)
        end
        RecEngine-->>Controller: OperationalRecommendationDTO
        Controller-->>Officer: 200 OK (Updated Recommendation)

    else Reject Recommendation
        Officer->>Controller: POST /api/dynamic-operations/recommendations/{id}/reject (reason)
        Controller->>RecEngine: rejectRecommendation(id, officerName, reason)
        RecEngine->>RecRepo: findById(id)
        RecEngine->>RecEngine: rec.reject(officerName, reason) [REJECTED]
        RecEngine->>RecRepo: save(rec)
        RecEngine->>AuditRepo: Save Event (RECOMMENDATION_REJECTED)
        RecEngine-->>Controller: OperationalRecommendationDTO
        Controller-->>Officer: 200 OK (Updated Recommendation)
    end
```

---

### 3.3 Cross-Module Coordination & Implementation Verification

Details how `CrossModuleDispatchServiceImpl` routes accepted recommendations to the authoritative module interfaces:

```mermaid
sequenceDiagram
    autonumber
    participant DispatchSvc as CrossModuleDispatchServiceImpl
    participant P1Audit as DynamicOperationalEventRepository
    participant P2Replanning as DynamicReplanningService (Person 2)
    participant P3Road as RoadNetworkService (Person 3)

    alt Target Module: PERSON_1 (Emergency Reporting & Priority)
        DispatchSvc->>P1Audit: Save Event (PRIORITY_REASSESSMENT_REQUESTED)
        Note over DispatchSvc,P1Audit: Person 1 priority event published via audit log
        DispatchSvc-->>DispatchSvc: DispatchOutcome(SUCCESS, "Forwarded to Person 1 queue")

    else Target Module: PERSON_2 (Rescue Operations)
        DispatchSvc->>P2Replanning: processConditionChange(ReplanningEvent)
        alt Replanning Succeeded / Revised Plan Generated
            P2Replanning-->>DispatchSvc: DynamicReplanningResultDTO (revised plan, blocked missions)
            DispatchSvc-->>DispatchSvc: DispatchOutcome(SUCCESS, "Revised plan proposal generated")
        else Replanning Infeasible / No Alternate Waterway
            P2Replanning-->>DispatchSvc: DynamicReplanningResultDTO (noFeasiblePlan = true)
            DispatchSvc-->>DispatchSvc: DispatchOutcome(FAILURE, "No feasible alternative waterway")
        end

    else Target Module: PERSON_3 (Supplies Logistics & Road Routing)
        DispatchSvc->>P3Road: blockRoad(fromNode, toNode, reason)
        DispatchSvc->>P3Road: findShortestPath(fromNode, toNode)
        Note over DispatchSvc,P3Road: Person 3 lacks automated active mission rerouting API
        DispatchSvc-->>DispatchSvc: DispatchOutcome(SUCCESS, "Road blocked. Manual truck diversion required")
    end
```

---

## 4. Activity Diagram: Dynamic Operations Lifecycle

```mermaid
flowchart TD
    Start([Condition Event Detected or Simulated]) --> Ingest[Validate Event & Assign Correlation ID]
    Ingest --> AuditLog1[Record Event in Dynamic Operational Audit]
    AuditLog1 --> Scan[Correlate & Scan Active Routes and Zone Requests]
    
    Scan --> AnomalyDecision{Anomaly Detected?}
    AnomalyDecision -- No --> Nominal[Update System Status to Nominal]
    AnomalyDecision -- Yes --> GenRec[Generate Operational Recommendation PENDING_REVIEW]
    
    GenRec --> OfficerDecision{Officer Review}
    OfficerDecision -- Reject with Reason --> MarkRejected[Transition to REJECTED]
    MarkRejected --> AuditLog2[Audit: Recommendation Rejected]
    AuditLog2 --> End([Lifecycle Complete])

    OfficerDecision -- Approve & Accept --> MarkAccepted[Transition to ACCEPTED]
    MarkAccepted --> MarkPending[Transition to IMPLEMENTATION_PENDING]
    MarkPending --> AuditLog3[Audit: Recommendation Accepted]
    
    AuditLog3 --> DispatchModule[Dispatch to Target Module Interface]
    DispatchModule --> ModuleOutcome{Target Module Verification}
    
    ModuleOutcome -- Verified Success --> MarkDone[Transition to IMPLEMENTED]
    MarkDone --> AuditLog4[Audit: Implementation Confirmed]
    
    ModuleOutcome -- Module Exception / Blocked --> MarkFailed[Transition to IMPLEMENTATION_FAILED]
    MarkFailed --> AuditLog5[Audit: Implementation Failed]

    AuditLog4 --> End
    AuditLog5 --> End
```

---

## 5. Active Mission Route Topological Schematic

### Concept and Truthful Design
The Dynamic Operations dashboard features an **interactive SVG topological schematic canvas** (`ops-schematic-svg`) rather than synthetic GPS coordinates. It maps actual nodes and corridors defined across the codebase:

```
           [SHELTER-1 (Highland)]
                  |
     (Waterway)   |
                  |
[HQ_STAGING] === [Zone A] =============== [Zone B]
      \\         //     \\               //      \\
 (Road)\\       //(Water)\\ (Road)      //(Water) \\ (Road)
        \\     //         \\           //          \\
      [Depot 1] ========= [SHELTER-2] =========== [SHELTER-3]
         ||                     \\                     ||
         || (Road)               \\ (Water)            || (Road)
         ||                       \\                   ||
      [Zone C] ================= [Zone D] ======== [Depot 2]
```

### Visual Semantics
- **Corridors:**
  - Blue dashed lines (`#0284c7`): Waterway navigation corridors (Person 2).
  - Slate gray lines (`#475569`): Overland road networks (Person 3).
  - Red glowing dashes (`#ef4444`): Blocked segments / hazard zones with alert icons.
- **Active Missions:**
  - Cyan lines & markers (`#06b6d4`): Watercraft rescue missions.
  - Amber lines & markers (`#f59e0b`): Overland relief delivery trucks.
  - Crimson lines & markers (`#ef4444`): Active missions traversing an alert/blocked corridor.
- **Interactivity:**
  - Clicking any mission highlights its route, waypoints, and asset in the **Tactical Mission Inspector**.
  - Clicking any node displays intersecting waterways, roads, and active missions passing through that waypoint.

---

## 6. Complete REST API Specification

All Person 4 endpoints are served under `/api/dynamic-operations/*` with uniform JSON payloads and standard HTTP response codes.

| Method | Endpoint | Description | Request Body | Response Codes |
|---|---|---|---|---|
| `GET` | `/api/dynamic-operations/summary` | Executive KPI operational summary | None | `200 OK` |
| `POST` | `/api/dynamic-operations/simulate-condition` | Ingests simulated condition & detects anomalies | `SimulateConditionEventDTO` | `200 OK`, `400 Bad Request` |
| `GET` | `/api/dynamic-operations/alerts` | Active special-case & anomaly alerts | None | `200 OK` |
| `GET` | `/api/dynamic-operations/recommendations` | Query recommendations (`?state=...`) | None | `200 OK` |
| `POST` | `/api/dynamic-operations/recommendations/{id}/accept` | Officer accepts & dispatches recommendation | `RecommendationDecisionRequestDTO` | `200 OK`, `400 Bad Request`, `404 Not Found` |
| `POST` | `/api/dynamic-operations/recommendations/{id}/reject` | Officer rejects recommendation | `RecommendationDecisionRequestDTO` | `200 OK`, `400 Bad Request`, `404 Not Found` |
| `GET` | `/api/dynamic-operations/active-routes` | Cross-module active mission routes | None | `200 OK` |
| `GET` | `/api/dynamic-operations/audit-log` | Append-only immutable operational audit log | None | `200 OK` |

### Sample Payloads

#### Condition Simulation Request (`POST /api/dynamic-operations/simulate-condition`)
```json
{
  "eventType": "WATERWAY_HAZARD",
  "zone": "Zone A",
  "waterLevel": 3.8,
  "fromNode": "Zone A",
  "toNode": "Zone B",
  "severity": "HIGH",
  "operatorName": "Tactical Duty Officer",
  "reason": "Submerged debris obstruction blocking watercraft navigation corridor."
}
```

#### Recommendation Acceptance Request (`POST /api/dynamic-operations/recommendations/{id}/accept`)
```json
{
  "officerName": "DISASTER_OPERATIONS_OFFICER",
  "notes": "Approved for tactical rerouting. Forward to Person 2 waterway replanner."
}
```

#### Recommendation Rejection Request (`POST /api/dynamic-operations/recommendations/{id}/reject`)
```json
{
  "officerName": "DISASTER_OPERATIONS_OFFICER",
  "reason": "On-scene field team reports hazard cleared; no rerouting required."
}
```

---

## 7. Database Schema & JPA Entity Model

Person 4 persists its state across two dedicated tables:

### 1. `operational_recommendations` Table
Tracks tactical recommendations through their 6-state lifecycle:
- `id` (BIGINT, Primary Key, Auto-increment)
- `reference_code` (VARCHAR(64), Unique, Indexed)
- `correlation_id` (VARCHAR(128), Indexed)
- `target_module` (VARCHAR(32), Enum: `PERSON_1`, `PERSON_2`, `PERSON_3`, `PERSON_4`)
- `state` (VARCHAR(32), Enum: `PENDING_REVIEW`, `ACCEPTED`, `REJECTED`, `IMPLEMENTATION_PENDING`, `IMPLEMENTED`, `IMPLEMENTATION_FAILED`)
- `severity` (VARCHAR(32), Enum: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`)
- `action_type` (VARCHAR(64))
- `target_entity_id` (VARCHAR(128))
- `summary` (VARCHAR(255))
- `proposed_action` (TEXT)
- `trigger_condition` (TEXT)
- `recommended_at` (TIMESTAMP)
- `decided_at` (TIMESTAMP)
- `decided_by` (VARCHAR(100))
- `decision_notes` (TEXT)
- `implemented_at` (TIMESTAMP)
- `implementation_outcome` (TEXT)

### 2. `dynamic_operational_audit` Table
Immutable, append-only operational audit trail:
- `id` (BIGINT, Primary Key, Auto-increment)
- `correlation_id` (VARCHAR(128), Indexed)
- `target_module` (VARCHAR(32))
- `event_type` (VARCHAR(64))
- `actor` (VARCHAR(100))
- `details` (TEXT)
- `recommendation_ref_code` (VARCHAR(64))
- `timestamp` (TIMESTAMP)

---

## 8. Ownership Boundaries & Integration Contracts

| Module | Canonical Owner | Boundary Rule | Person 4 Integration Contract |
|---|---|---|---|
| **Person 1** | Incident Reporting & Priority Queue | Owns severity, ML assessment, priority queue ordering, citizen requests. | Dispatches `PRIORITY_REASSESSMENT_REQUESTED` events. Never mutates priority scores directly. |
| **Person 2** | Water Rescue & Evacuation | Owns watercraft assets, rescue missions, waterway graph, dynamic replanning. | Calls `dynamicReplanningService.processConditionChange(ReplanningEvent)` and `dynamicReplanningService.getActiveBlockedEdges()`. Respects real routing results. |
| **Person 3** | Supplies Logistics & Land Routing | Owns depots, inventory ledgers, delivery plans, truck fleet, overland road graph. | Calls `RoadNetworkService.blockRoad()` and `RoadNetworkService.findShortestPath()`. Evaluates active delivery stops. Accurately reports in-flight rerouting limitations. |
| **Person 4** | Special Cases & Dynamic Operations | Owns condition intake, cross-module anomaly correlation, recommendation governance, schematic map. | Aggregates all active routes and logs all decisions in append-only audit trail. |

---

## 9. Technical Limitations & Boundary Disclosure

1. **Person 3 In-Flight Delivery Rerouting:**  
   Person 3's `RoadNetwork` allows blocking edges and recalculating shortest paths for new plans, but does **not** provide an automated in-flight rerouting API for missions already marked `IN_TRANSIT`. Person 4 records the road blockage, logs an operational directive, and reports:  
   `"Road segment blocked. Person 3 lacks automated in-flight truck rerouting; manual officer stop diversion required."`
2. **Topological Schematic Visualization:**  
   Because the system does not receive live GPS streaming from real-world IoT sensors, the dashboard uses a topological schematic map reflecting canonical network connectivity.
3. **In-Memory Singleton Test Isolation:**  
   Person 2's `InMemoryRescueMissionRepository` and `DynamicReplanningServiceImpl` hold static/in-memory state across test executions. Person 4 tests call `dynamicReplanningService.resetDynamicConditions()` and cleanup missions in `@BeforeEach` and `@AfterEach` to ensure strict test isolation.

---

## 10. Verification, Testing, and Run Instructions

### Automated Test Suite
Person 4 includes **33 comprehensive unit and integration tests** verifying:
- Domain persistence, reference code generation, and state transitions (`DynamicDomainModelPersistenceTest`).
- Condition ingestion, validation, and anomaly correlation (`DynamicConditionServiceTest`).
- Recommendation approval and rejection lifecycle (`RecommendationEngineServiceTest`).
- Cross-module route aggregation and alert filtering (`ActiveRouteAggregatorServiceTest`).
- REST controller endpoints, validation, and status codes (`DynamicOperationsControllerTest`).

To execute the complete test suite:
```bash
mvn test
```
*Current Suite Status:* **347 tests run, 0 failures, 0 errors, 0 skipped.**

### Running the Application
1. **Start the Spring Boot Application:**
   ```bash
   mvn spring-boot:run
   ```
2. **Access the Web Dashboard:**
   Open a browser and navigate to:  
   `http://localhost:8080`  
   Click on **Tab 7: "Special Cases & Dynamic Operations"** in the top navigation bar.

3. **Verify Interactive Features:**
   - **Simulate Condition:** Ingest a water level surge or waterway hazard in Section 1.
   - **Observe Anomaly Feed:** Review live alerts in Section 2.
   - **Review Recommendations:** Inspect generated recommendations in Section 3, then test the **Accept** and **Reject** modals.
   - **Inspect Tactical Map:** Click nodes and active mission routes on the SVG schematic canvas in Section 4.
   - **Inspect Authoritative Routes:** View active missions in Section 5 and click "Inspect Map".
   - **Audit Trail:** Verify all simulated events, decisions, and dispatches in Section 6.

