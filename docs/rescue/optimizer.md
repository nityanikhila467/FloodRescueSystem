# Rescue Plan Optimizer Specification

The optimization engine ([`DefaultRescuePlanOptimizer`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/optimization/DefaultRescuePlanOptimizer.java)) evaluates the cross-product of available boats, qualified rescue crews, navigable routes, and destination shelters to produce a ranked recommendation along with alternative and rejected candidate plans.

---

## 1. Stage 1: Hard Safety & Feasibility Constraints

Candidate configurations violating any of the following 8 hard constraints are disqualified immediately in [`ConstraintChecker.java`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/optimization/ConstraintChecker.java):

| Constraint | Evaluation Logic | Failure Type |
| :--- | :--- | :--- |
| **1. Boat Availability** | `boat.isAvailable() == true` | `RESOURCE_UNAVAILABLE` |
| **2. Crew Availability** | `team.isAvailable() == true` | `RESOURCE_UNAVAILABLE` |
| **3. Swift Water & Draft** | If water flow is `RAPID`/`TORRENTIAL`, boat must have `swiftWaterCapable == true`. Water depth must exceed `boat.draftMeters + 0.1m` safety buffer. | `BOAT_UNSUITABLE_FOR_WATER` |
| **4. Crew Qualifications** | If current is rapid, team must hold `SWIFT_WATER_RESCUE`. If request has critical casualties, team must hold `PARAMEDIC_TRIAGE` or `CRITICAL_CARE`. | `TEAM_LACKS_QUALIFICATION` |
| **5. Medical Equipment** | If request has critical casualties, boat must be equipped with `STRETCHER` or `TRAUMA_FIRST_AID_KIT`. | `REQUIRED_EQUIPMENT_MISSING` |
| **6. Trip Count Limit** | Required trips must not exceed `maxPermissibleTrips` (default: 6 trips). | `INSUFFICIENT_BOAT_CAPACITY` |
| **7. Shelter Capacity & Medical** | Shelter must be `open == true` and `canAccommodate(peopleCount)`. If critical casualties exist, shelter must provide `medicalSupportAvailable == true`. | `SHELTER_FULL_OR_CLOSED` / `SHELTER_LACKS_MEDICAL` |
| **8. Waterway Navigability** | Dijkstra route must not be blocked (`route.isBlocked() == false`). Excludes active blocked waterway edges. | `NO_NAVIGABLE_ROUTE` |

---

## 2. Stage 2: Multi-Trip Schedule Modeling

When evacuee headcount exceeds watercraft capacity, [`TripSchedule`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/domain/value/TripSchedule.java) calculates required legs and total duration:

$$\text{tripsNeeded} = \left\lceil \frac{\text{totalPeople}}{\text{boatCapacity}} \right\rceil$$

$$\text{finalTripPeople} = \begin{cases} \text{boatCapacity}, & \text{if } \text{totalPeople} \pmod{\text{boatCapacity}} = 0 \\ \text{totalPeople} \pmod{\text{boatCapacity}}, & \text{otherwise} \end{cases}$$

$$\text{estimatedTotalTimeMinutes} = (2 \times \text{tripsNeeded} - 1) \times \text{oneWayMinutes} + (\text{tripsNeeded} - 1) \times 10.0\text{ min turnaround}$$

* *Note*: The final leg terminates upon arrival at the shelter, requiring $(2 \times \text{trips} - 1)$ directional transits. Each intermediate turnaround adds a 10-minute evacuee loading/unloading buffer.

---

## 3. Stage 3: Penalty Scoring Formula & Weights

Scoring in [`PlanScore.java`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/domain/value/PlanScore.java) is **penalty-based**: a **lower score indicates higher operational suitability**.

$$\text{Total Score} = \max\Big(0.0,\; \text{TimePenalty} + \text{TripPenalty} + \text{DistancePenalty} - \text{ShelterBonus}\Big)$$

### Component Formulas & Parameters:
1. **Response Time Penalty**:
   $$\text{TimePenalty} = \text{estimatedTotalTimeMinutes} \times 1.5 \times \text{UrgencyWeight}$$
   * Severity Multipliers ([`PlanScoringConfig`](file:///Users/nityanikhilareddyyeragamreddy/Desktop/FloodRescueSystem/src/main/java/com/floodrescue/rescue/optimization/PlanScoringConfig.java)):
     * `CRITICAL`: **2.5**
     * `HIGH`: **1.8**
     * `MEDIUM`: **1.2**
     * `LOW`: **1.0**
2. **Multi-Trip Penalty**:
   $$\text{TripPenalty} = (\text{tripsNeeded} - 1) \times 20.0$$
3. **Route Distance Penalty**:
   $$\text{DistancePenalty} = \text{distanceKm} \times 2.0$$
4. **Shelter Capacity Buffer Bonus**:
   $$\text{ShelterBonus} = \left(\frac{\text{ShelterRemainingCapacity}}{\text{ShelterTotalCapacity}}\right) \times 15.0$$
   *(Shelters with ample remaining capacity deduct penalty points, discouraging shelter overcrowding).*

---

## 4. Deterministic Ranking & Tie-Breakers

Feasible plans are sorted deterministically in `DefaultRescuePlanOptimizer`:
1. **Total Penalty Score** ascending (primary).
2. **Estimated Response Time** ascending (secondary).
3. **Boat Capacity** descending (tertiary: prefers larger safety margin).
4. **Plan ID** ascending alphabetical (deterministic tie-breaker).

The top plan becomes the **Recommended Plan**. All other feasible candidates become **Alternative Plans**.

---

## 5. Worked Examples

### Example 1: 48-Person Evacuation (Zone B $\rightarrow$ Shelter 2)
* **Parameters**: 48 evacuees, Severity: `HIGH` (multiplier: 1.8).
* **Candidate**: SeaArk Inundation Pro (Cap: 16), Team Bravo, Shelter 2 (Cap: 200, Remaining: 180, Ratio: 0.90).
* **Route**: Zone 2 to Shelter 2: distance 2.5 km, one-way time: 8.0 min.
* **Calculations**:
  * $\text{trips} = \lceil 48 / 16 \rceil = 3 \text{ trips}$.
  * $\text{totalTime} = (2 \times 3 - 1) \times 8.0 + (3 - 1) \times 10.0 = 40.0 + 20.0 = 60.0 \text{ min}$.
  * $\text{TimePenalty} = 60.0 \times 1.5 \times 1.8 = 162.0$.
  * $\text{TripPenalty} = (3 - 1) \times 20.0 = 40.0$.
  * $\text{DistancePenalty} = 2.5 \times 2.0 = 5.0$.
  * $\text{ShelterBonus} = 0.90 \times 15.0 = 13.5$.
  * **$\text{Total Score} = 162.0 + 40.0 + 5.0 - 13.5 = 193.5$**.

### Example 2: 28-Person Rescue (Zone A $\rightarrow$ Shelter 1)
* **Parameters**: 28 people, Severity: `HIGH` (multiplier: 1.8).
* **Candidate**: Zodiac Swift-1 (Cap: 16), Team Alpha, Shelter 1 (Cap: 150, Remaining: 150, Ratio: 1.0).
* **Route**: Zone 1 to Shelter 1: distance 2.0 km, one-way time: 6.0 min.
* **Calculations**:
  * $\text{trips} = \lceil 28 / 16 \rceil = 2 \text{ trips}$ (Trip 1: 16, Trip 2: 12).
  * $\text{totalTime} = (2 \times 2 - 1) \times 6.0 + (2 - 1) \times 10.0 = 18.0 + 10.0 = 28.0 \text{ min}$.
  * $\text{TimePenalty} = 28.0 \times 1.5 \times 1.8 = 75.6$.
  * $\text{TripPenalty} = (2 - 1) \times 20.0 = 20.0$.
  * $\text{DistancePenalty} = 2.0 \times 2.0 = 4.0$.
  * $\text{ShelterBonus} = 1.0 \times 15.0 = 15.0$.
  * **$\text{Total Score} = 75.6 + 20.0 + 4.0 - 15.0 = 84.6$**.

### Example 3: 4-Person Follow-up Mission (Zone A $\rightarrow$ Shelter 1)
* **Parameters**: 4 remaining evacuees, Severity: `HIGH` (multiplier: 1.8).
* **Candidate**: Zodiac Swift-1 (Cap: 16), Team Alpha, Shelter 1.
* **Calculations**:
  * $\text{trips} = \lceil 4 / 16 \rceil = 1 \text{ trip}$.
  * $\text{totalTime} = (2 \times 1 - 1) \times 6.0 + 0 = 6.0 \text{ min}$.
  * $\text{TimePenalty} = 6.0 \times 1.5 \times 1.8 = 16.2$.
  * $\text{TripPenalty} = (1 - 1) \times 20.0 = 0.0$.
  * $\text{DistancePenalty} = 2.0 \times 2.0 = 4.0$.
  * $\text{ShelterBonus} = 1.0 \times 15.0 = 15.0$.
  * **$\text{Total Score} = 16.2 + 0.0 + 4.0 - 15.0 = 5.2$**.

