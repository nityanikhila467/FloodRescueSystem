# Rescue & Evacuation Architecture

This document describes the architectural structure, packaging conventions, dependency boundaries, and integration mechanics connecting the Rescue & Evacuation module with the broader Flood Rescue system.

---

## 1. Package Structure

The module resides under `com.floodrescue.rescue` and strictly adheres to a hexagonal / clean architecture:

```
com.floodrescue.rescue
├── controller
│   └── RescueOperationsController.java           # REST API endpoints for tactical UI
├── domain
│   ├── enums
│   │   ├── EvacuationOutcomeType.java            # FULL_EVACUATION, PARTIAL_EVACUATION
│   │   ├── MissionStage.java                     # 5 milestone stages with valid transitions
│   │   ├── MissionStatus.java                    # DISPATCHED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
│   │   └── PlanStatus.java                       # FEASIBLE, APPROVED, REJECTED, EXPIRED
│   ├── model
│   │   ├── EvacuationRecord.java                 # Immutable delivery record per trip
│   │   ├── RescueAssessment.java                 # Append-only versioned assessment facts
│   │   ├── RescueMission.java                    # Operational field mission with audit trail
│   │   ├── RescuePlan.java                       # Complete tactical plan candidate
│   │   └── Shelter.java                          # Evacuation shelter entity with capacity accounting
│   └── value
│       ├── AccessCondition.java                  # Value object for terrain/water accessibility
│       ├── PlanScore.java                        # Multidimensional penalty score and explanation
│       ├── RouteSummary.java                     # Navigable water corridor, distance, waypoints
│       ├── TripSchedule.java                     # Multi-trip schedule, turnarounds, total ETA
│       └── WaterCondition.java                   # Hydrological metrics (depth, flow rate)
├── dto
│   ├── DynamicReplanningResultDTO.java           # Outcome of dynamic replanning simulation
│   ├── EvacuationRecordDTO.java                  # Serialized delivery record with shelter name
│   ├── OptimizationResultDTO.java                # Recommended, alternative, and rejected plans
│   ├── RecordTripRequestDTO.java                 # Inbound payload for logging trips
│   ├── RescueAssessmentDTO.java                  # Assessment intelligence with explicit "Unknown"
│   ├── RescueMissionDTO.java                     # Mission status, current stage, trip history
│   ├── RescuePlanDTO.java                        # Plan details, score, revision metadata
│   ├── ResourceSummaryDTO.java                   # Summary of fleet, crews, and shelters
│   └── SimulateConditionChangeRequestDTO.java    # Simulated condition change event payload
├── gateway
│   ├── MissionGateway.java                       # Interface for saving/retrieving field missions
│   ├── RequestGateway.java                       # Interface for interacting with Emergency Requests
│   ├── ResourceGateway.java                      # Interface for boat fleets and rescue crews
│   ├── ShelterGateway.java                       # Interface for evacuation shelter capacities
│   ├── SpecialCasesGateway.java                  # Interface for real-time condition alerts
│   ├── dto
│   │   ├── BoatResource.java                     # Watercraft capacity, speed, and capabilities
│   │   ├── ReplanningEvent.java                  # Condition change event payload
│   │   └── RescueTeamResource.java               # Rescue crew credentials and size
│   ├── impl
│   │   └── EmergencyRequestGatewayAdapter.java   # Real adapter reading Person 1's repositories
│   └── mock
│       ├── InMemoryMissionGateway.java           # In-memory mission persistence
│       ├── MockResourceGateway.java              # Demo boats and crews with reservation locks
│       ├── MockShelterGateway.java               # Demo shelters with reservation/admission logic
│       └── MockSpecialCasesGateway.java          # Pub-sub event broadcaster for simulations
├── optimization
│   ├── ConstraintChecker.java                    # Hard safety constraint evaluator
│   ├── DefaultRescuePlanOptimizer.java           # 3-stage cross-product optimizer
│   ├── DijkstraRoutePlanner.java                 # Real Dijkstra shortest path routing on waterways
│   ├── PlanScoringConfig.java                    # Objective penalty weights and multipliers
│   ├── RescuePlanOptimizer.java                  # Optimizer interface
│   └── RoutePlanner.java                         # Routing interface
├── repository
│   ├── EvacuationRecordRepository.java           # Repository interface for delivery trips
│   ├── InMemoryEvacuationRecordRepository.java   # Thread-safe in-memory trip storage
│   ├── InMemoryRescueAssessmentRepository.java   # Thread-safe in-memory assessment storage
│   ├── InMemoryRescueMissionRepository.java      # Thread-safe in-memory mission storage
│   ├── InMemoryRescuePlanRepository.java         # Thread-safe in-memory plan storage
│   ├── RescueAssessmentRepository.java           # Repository interface for assessments
│   ├── RescueMissionRepository.java              # Repository interface for missions
│   └── RescuePlanRepository.java                 # Repository interface for plans
└── service
    ├── DynamicReplanningService.java             # Interface for condition replanning
    ├── RescueAssessmentService.java              # Interface for synthesizing assessments
    ├── RescueMissionService.java                 # Interface for mission milestone tracking
    ├── RescuePlanningService.java                # Interface for plan generation and approval
    └── impl
        ├── DynamicReplanningServiceImpl.java     # Event processing, replanning, atomic handover
        ├── RescueAssessmentServiceImpl.java      # Assessment versioning and remaining headcount
        ├── RescueMissionServiceImpl.java         # Mission stage progression, outcomes, resolution
        └── RescuePlanningServiceImpl.java        # Optimizer orchestration, two-phase reservation
```

---

## 2. Dependency Direction & Hexagonal Architecture

The architecture enforces strict separation of concerns:

```
[ Frontend: index.html / app.js ]
                │  (JSON / HTTP REST)
                ▼
[ Controller: RescueOperationsController ]
                │
                ▼
[ Service Layer: Planning, Mission, Assessment, DynamicReplanning ]
          │                           │
          ▼                           ▼
[ Optimization Engine ]     [ Domain Models & Value Objects ]
(Dijkstra, Scoring,          (RescuePlan, RescueMission,
 ConstraintChecker)          RescueAssessment, Shelter, TripSchedule)
          │                           │
          ▼                           ▼
   [ Gateway Interfaces ] ◄───────────┘
   (RequestGateway, ResourceGateway, ShelterGateway, SpecialCasesGateway)
          │
          ├──► EmergencyRequestGatewayAdapter  ──► [ Person 1: JPA Repositories & PriorityManager ]
          ├──► MockResourceGateway             ──► [ Demo Data Fleet / Crews ]
          ├──► MockShelterGateway              ──► [ Demo Data Shelters ]
          └──► MockSpecialCasesGateway         ──► [ Demo Event Stream ]
```

### Key Principles:
1. **Domain Independence**: Domain models (`RescuePlan`, `RescueMission`, `RescueAssessment`) contain core business logic and do not depend on Spring Web, JPA annotations, or external modules.
2. **Gateway Abstraction**: The Rescue module interacts with other modules strictly via interfaces (`RequestGateway`, `ResourceGateway`, `ShelterGateway`, `SpecialCasesGateway`). No teammate's internal classes are directly imported.
3. **Immutability of Historical Data**: `EvacuationRecord` and `RescueAssessment` are immutable value-bearing records appended chronologically.

---

## 3. Integration with Person 1's Emergency Reporting Module

The integration with Person 1's existing module is mediated exclusively through [`EmergencyRequestGatewayAdapter`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/gateway/impl/EmergencyRequestGatewayAdapter.java).

```
+---------------------------------------+
|    Person 1: Emergency Reporting      |
|  - EmergencyRequestRepository (JPA)   |
|  - HistoryRepository (JPA)            |
|  - PriorityManager (PriorityQueue)    |
+---------------------------------------+
                   ▲
                   │ reads & writes via official contracts
+---------------------------------------+
|    EmergencyRequestGatewayAdapter     |
+---------------------------------------+
                   ▲
                   │ implements RequestGateway
+---------------------------------------+
|      Rescue & Evacuation Module       |
|  - RescuePlanningServiceImpl          |
|  - RescueMissionServiceImpl           |
|  - DynamicReplanningServiceImpl       |
+---------------------------------------+
```

### Specific Integration Touchpoints:
1. **Reading Requests**:
   * Queries `EmergencyRequestRepository.findAll()` and filters for tactical types (`RESCUE` and `EVACUATION`).
   * Reads original headcount (`peopleAffected` and `peopleInImmediateDanger`).
2. **Transitioning Status**:
   * Invokes `request.setStatus(newStatus)` and persists to `EmergencyRequestRepository`.
   * Automatically synchronizes with Person 1's in-memory `PriorityManager`: when a request transitions from `QUEUED` to `ASSIGNED`, `priorityManager.remove(requestId)` is called to withdraw it from the unassigned intake queue.
3. **Audit Trail Recording (F13, F14)**:
   * Every status transition, plan expiration, mission blockage, and evacuation delivery creates a new `RequestEvent` saved to `HistoryRepository`.
   * Action types logged: `STATUS_CHANGE`, `EVACUATION_PROGRESS`, `PLAN_EXPIRED`, `MISSION_BLOCKED`, `REVISED_PLAN_APPROVED`.
4. **Resolution Lifecycle**:
   * When an evacuation trip is logged or mission completion is confirmed, `RescueMissionServiceImpl` tallies total delivered people across all missions. If total delivered equals or exceeds the original headcount and remaining is 0, it calls `transitionRequestStatus(requestId, RequestStatus.RESOLVED, actor, ...)`.
   * If evacuees remain in the zone, the request remains strictly `IN_PROGRESS`.

