# State & Status Lifecycle Transitions

This document specifies the states, valid transitions, and operational triggers governing `RescuePlan`, `RescueMission`, and `EmergencyRequest`.

---

## 1. RescuePlan Lifecycle

```
       [ Optimize Request ]
                │
                ▼
          ┌────────────┐
          │  FEASIBLE  │
          └─────┬──────┘
       ┌────────┼───────────────┐
       │ (Approve)              │ (Reject)
       ▼        │               ▼
┌──────────────┐│ (Condition   ┌──────────────┐
│   APPROVED   ││  Change)     │   REJECTED   │
└──────┬───────┘▼              └──────────────┘
       │  ┌────────────┐
       └─►│  EXPIRED   │◄── (Superseded by alternative approval)
          └────────────┘
```

| Current Status | Target Status | Triggering Action / API | Business Rules & Side Effects |
| :--- | :--- | :--- | :--- |
| *None* | `FEASIBLE` | `POST /api/rescue-operations/plans/generate/{reqId}` | Generated if all 8 hard constraints pass. |
| `FEASIBLE` | `APPROVED` | `POST /api/rescue-operations/plans/{planId}/approve` | Operator approves. Atomically reserves boat, team, and shelter capacity. Creates `RescueMission`. Transitions request to `ASSIGNED`. |
| `FEASIBLE` | `REJECTED` | `POST /api/rescue-operations/plans/{planId}/reject` | Operator declines plan with mandatory reason. |
| `FEASIBLE` | `EXPIRED` | `POST /api/rescue-operations/simulation/condition-change` | Triggered when a route blocks or shelter closes before approval. |
| `FEASIBLE` | `EXPIRED` | On approval of a competing alternative plan | When one plan is approved, all alternative feasible plans for the same request are marked `EXPIRED`. |
| `APPROVED` | `EXPIRED` | `POST /api/rescue-operations/plans/{revisedPlanId}/approve-revised` | When a revised plan is approved, the superseded approved plan is marked `EXPIRED` and its resources released. |

---

## 2. RescueMission Lifecycle & Milestone Stages

```
[ Plan Approved ] ──► (Create Mission)
                             │
                             ▼
                    ┌──────────────────┐
                    │ 1. DISPATCHED    │  (Status: DISPATCHED)
                    └────────┬─────────┘
                             │ (arrived)
                             ▼
                    ┌──────────────────┐
                    │ 2. ARRIVED_SCENE │  (Status: IN_PROGRESS)
                    └────────┬─────────┘
                             │ (start_evac)
                             ▼
                    ┌──────────────────┐
                    │ 3. EVAC_STARTED  │  (Status: IN_PROGRESS)
                    └────────┬─────────┘
                             │ (arrived_shelter)
                             ▼
                    ┌──────────────────┐
                    │ 4. ARRIVED_SHEL  │  (Status: IN_PROGRESS)
                    └────────┬─────────┘
                             │ (confirm_completion)
                             ▼
                    ┌──────────────────┐
                    │ 5. CONFIRMED     │  (Status: COMPLETED)
                    └──────────────────┘

* In any active stage, an environmental alert triggers:
  Active Stage ──(Condition Alert)──► Status: BLOCKED ──(Approve Revised Plan)──► Status: IN_PROGRESS
```

| Milestone Stage | Mission Status | Triggering Action | Operational Side Effects |
| :--- | :--- | :--- | :--- |
| `PLAN_APPROVED` | `IN_PROGRESS` | `MissionGateway.createMission(...)` | Initial creation upon plan approval. |
| `DISPATCHED` | `DISPATCHED` | `POST .../stage?action=dispatch` | Responders mobilised to coordinates. |
| `ARRIVED_AT_SCENE`| `IN_PROGRESS` | `POST .../stage?action=arrived` | Units on scene. Transitions request to `IN_PROGRESS`. |
| `EVACUATION_STARTED`| `IN_PROGRESS` | `POST .../stage?action=start_evac` | Physical extraction commenced. |
| `ARRIVED_AT_SHELTER`| `IN_PROGRESS` | `POST .../stage?action=arrived_shelter` | Flotilla docked at destination shelter. |
| `COMPLETION_CONFIRMED`| `COMPLETED` | `POST .../stage?action=confirm_completion` | Verified completion. Releases boat, crew, and shelter capacity. If people remain, request stays `IN_PROGRESS`. If fully evacuated, request transitions to `RESOLVED`. |
| *Any Active Stage* | `BLOCKED` | `SpecialCasesGateway.publishEvent(...)` | Field hazard obstruction. Dispatched missions are never silently altered in the field. |
| `BLOCKED` | `IN_PROGRESS` | `POST .../plans/{revisedId}/approve-revised` | Explicit operator approval of revised corridor resumes mission. |
| *Any Active Stage* | `CANCELLED` | `missionService.cancelMission(...)` | Mission aborted. Releases resources and re-queues request (`QUEUED`). |

---

## 3. EmergencyRequest Lifecycle (Person 1's Module)

The Rescue module transitions the emergency request through official gateway contracts:

```
[ QUEUED ] ──(Approve Plan)──► [ ASSIGNED ] ──(Arrive / Record Trip)──► [ IN_PROGRESS ]
                                                                               │
                                    ┌──────────────────────────────────────────┴────────────────┐
                                    ▼                                                           ▼
                      (Trip / Mission Completed with                              (Final Trip Completed with
                       Remaining People > 0)                                       Delivered == Original & Remaining == 0)
                                    │                                                           │
                                    ▼                                                           ▼
                             [ IN_PROGRESS ]                                              [ RESOLVED ]
                        (New Mission deployed for                                  (Request fully closed;
                         remaining evacuees)                                        Plan Rescue disabled)
```

### Action Trigger Matrix:

| Current Request Status | Target Request Status | Triggering Action in Rescue Module |
| :--- | :--- | :--- |
| `QUEUED` | `ASSIGNED` | Operator approves candidate rescue plan (`POST /api/rescue-operations/plans/{id}/approve`). Removed from `PriorityManager`. |
| `ASSIGNED` | `IN_PROGRESS` | Operator clicks "2. Arrived on Scene" (`action=arrived`) or logs first delivery trip. |
| `IN_PROGRESS` | `IN_PROGRESS` | Evacuation trip logged with `peopleRemaining > 0`. |
| `IN_PROGRESS` | `IN_PROGRESS` | Mission 1 confirmed completed with evacuees remaining in zone. |
| `IN_PROGRESS` | `IN_PROGRESS` | Mission 2 approved for remaining evacuees. Status preserved as `IN_PROGRESS`. |
| `IN_PROGRESS` | `RESOLVED` | Final trip logged leaving `0` remaining, or completion confirmed when `totalDelivered >= originalPeople` across all missions. |

