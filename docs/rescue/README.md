# Rescue & Evacuation Planning Module

The **Rescue & Evacuation Planning** module is the tactical execution engine of the Flood Rescue & Resource Allocation System. It provides real-time water rescue fleet planning, multi-objective constraint optimization, field mission tracking, partial evacuation accounting, and dynamic replanning in response to changing flood conditions.

---

## 1. Module Scope & Purpose

* **Tactical Fleet & Crew Assignment**: Matches watercraft (`BoatResource`) and specialized rescue teams (`RescueTeamResource`) to assessed emergency rescue and evacuation requests.
* **Algorithmic Plan Optimization**: Performs hard safety constraint filtering, multi-trip schedule generation, and multi-factor penalty scoring across available boats, crews, routes, and destination shelters.
* **Two-Phase Reservation & Operator Approval**: Generates recommended and alternative feasible plans, allowing human incident commanders to inspect candidates and explicitly approve or reject proposals.
* **Field Mission Lifecycle Tracking**: Advances rescue missions through 5 milestone stages: Dispatched $\rightarrow$ Arrived on Scene $\rightarrow$ Evacuation Started $\rightarrow$ Arrived at Shelter $\rightarrow$ Completion Confirmed.
* **Partial Evacuation Accounting**: Records multi-trip deliveries, tracks remaining people in the flood zone, retains requests in `IN_PROGRESS` until all individuals are evacuated, and seamlessly plans subsequent missions for remaining evacuees.
* **Dynamic Condition Replanning**: Integrates with the special-cases gateway to detect blocked waterway corridors, closed/overcrowded shelters, and equipment failures, automatically expiring invalid plans, blocking affected active missions, and generating revised routing proposals.

---

## 2. How to Run the Application

### Prerequisites
* **Java 21** or later (`java -version`)
* **Maven 3.8+** (or use the repository Maven wrapper if available)

### Launching the Application
Execute the following command in the project root:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=preview
```
Once the Spring Boot banner appears and the server initializes:
* Open your browser and navigate to: **`http://localhost:8080`**
* The web UI contains the **Emergency Intake Form**, **Operational Priority Queue**, **Rescue & Evacuation Operations Center**, and **Request Explorer & Audit Trail**.

---

## 3. How to Run Automated Tests

To execute the entire test suite (including Person 1's unit/integration tests and all Rescue module tests):
```bash
mvn test
```
To run only the Rescue module tests:
```bash
mvn test -Dtest="com.floodrescue.rescue.**.*Test"
```

---

## 4. Step-by-Step Demonstration Scripts

### Script A: 28-Person Partial Evacuation & Sequential Missions
**Objective**: Demonstrate that a request of 28 people can be evacuated across two separate missions, warning the operator on premature completion, re-planning for the remaining 4 individuals, and automatically resolving the request once everyone is safe.

1. **Submit Emergency Request**:
   * Navigate to the **Emergency Intake** tab.
   * People in Immediate Danger / Affected: **28**.
   * Zone: **Zone A**.
   * Immediate Danger: **Checked (Yes)**.
   * Emergency Need: Select **Tactical Rescue**.
   * Click **Submit Emergency Request**. Note the generated Request ID (e.g. `#1`).
2. **Generate Mission 1**:
   * Switch to the **Rescue & Evacuation Operations** tab.
   * In the **Active Tactical Requests Queue**, locate Request `#1` and click **Plan Rescue**.
   * The optimization workspace renders:
     * People to Rescue: **28**.
     * Recommended Plan: Recommends boat (e.g. Zodiac Swift-1 with capacity 16), crew, shelter (North Civic Arena), and schedule (2 trips required).
   * Click **Approve Recommended Plan**.
3. **Execute Mission 1**:
   * In the **Active Tactical Mission Execution** workspace:
     * Click **1. Dispatch Units**.
     * Click **2. Arrived on Scene**.
     * Click **3. Start Evacuation**.
     * Click **4. Arrived at Shelter**.
4. **Record Partial Delivery Trip 1**:
   * In the **Record Evacuation Delivery Trip** form:
     * Trip #: `1`
     * Picked Up: `24`
     * Delivered Safe: `24`
     * Remaining in Zone: `4`
     * Destination Shelter: `[DEMO DATA] North Civic Arena Triage Center`
     * Trip Notes: `Delivered 24 individuals. 4 remain on high ground.`
     * Click **Log Delivery Trip Record**.
   * Notice:
     * The form clears to blank.
     * The trip appears in the table showing `[DEMO DATA] North Civic Arena Triage Center` instead of `SHELTER-1`.
     * The request table shows: **28 original, 24 delivered, 4 remaining**.
5. **Confirm Completion of Mission 1 (Warning Trigger)**:
   * Click **5. Confirm Completion**.
   * A browser confirmation dialog pops up:
     > *"Warning: 4 people still remain in the flood zone! Completing this mission will release assigned resources, but the emergency request will remain IN_PROGRESS until a subsequent rescue mission is planned and deployed for the remaining individuals. Do you want to confirm mission completion?"*
   * Click **OK**.
   * Mission 1 moves to **COMPLETED** and releases resources.
   * Request `#1` **remains IN_PROGRESS** with **Plan Rescue** enabled.
6. **Deploy Mission 2 for Remaining 4 Evacuees**:
   * Click **Plan Rescue** next to Request `#1`.
   * Notice the tactical assessment workspace automatically shows: **People to Rescue: 4**!
   * The optimizer plans 1 trip for the 4 remaining evacuees.
   * Click **Approve Recommended Plan**. Mission 2 is created for Request `#1`.
7. **Complete Final Evacuation**:
   * Progress Mission 2 stages to **Arrived at Shelter**.
   * Record Trip 1 for Mission 2: Delivered `4`, Remaining `0`.
   * Click **5. Confirm Completion**.
   * Notice: No warning dialog appears (0 people remain).
   * Request `#1` transitions to **RESOLVED** and the action button displays **Evacuated**.
   * Switch to **Request Explorer** to verify the audit log entries (`STATUS_CHANGE` to `RESOLVED`, `EVACUATION_PROGRESS`).

---

### Script B: 48-Person Multi-Trip Schedule Optimization
**Objective**: Verify algorithmic multi-trip scheduling and capacity calculations.

1. **Submit 48-Person Request**:
   * In **Emergency Intake**, submit an Evacuation request for **48** people in **Zone B**.
2. **Optimize Rescue Plan**:
   * Go to **Rescue & Evacuation Operations** and click **Plan Rescue**.
   * Inspect the recommended plan:
     * Boat: SeaArk Inundation Pro (Passenger Capacity: 16).
     * Trips Needed: **3 Trips** ($\lceil 48 / 16 \rceil = 3$).
     * Schedule ETA: Displays round-trip water transit time $((2 \times 3 - 1) \times \text{oneWayTime} + \text{turnaround buffer})$.
3. **Execution**:
   * Approve plan, dispatch mission, and record 3 sequential delivery trips of 16 passengers each until 0 remain.

---

### Script C: Dynamic Replanning & Special-Cases Simulation
**Objective**: Demonstrate condition change handling for unapproved plans and active field missions.

1. **Route Blocked on Unapproved Plan**:
   * Submit a rescue request in Zone A (10 people).
   * Click **Plan Rescue**. The recommended plan uses corridor `Z1-SH1`. **Do not approve yet.**
   * Under **Simulate Condition Change [DEMO DATA]**:
     * Event Type: **Route Blocked (Waterway Debris)**.
     * Target Entity: `[Route Edge] Zone A to North Civic Arena (Z1-SH1)`.
     * Click **Simulate**.
   * Verify: The unapproved plan transitions to `EXPIRED`. A revised plan proposal is automatically computed and displayed re-routing through an alternative navigable corridor.
2. **Shelter Closed on Active Field Mission**:
   * Dispatch an active mission heading to `SHELTER-1`.
   * Under **Simulate Condition Change**:
     * Event Type: **Shelter Full or Closed**.
     * Target Entity: `[Shelter] North Civic Arena Triage Center (SHELTER-1)`.
     * Click **Simulate**.
   * Verify:
     * The mission status badge changes immediately to **BLOCKED**.
     * A yellow banner **Dynamic Replanning Proposal Generated** appears proposing `SHELTER-2`.
     * Notice: Previous resources remain held until the operator clicks **Approve Revised Plan & Resume Mission**.
   * Click **Approve Revised Plan & Resume Mission**.
     * The mission updates to the new plan, resumes (`IN_PROGRESS`), and releases the old shelter reservation.
3. **Closed Shelter Trip Form Guard**:
   * In the **Record Evacuation Delivery Trip** form, observe that `SHELTER-1` is excluded or disabled from the destination shelter select dropdown.
   * If a trip is submitted targeting a closed shelter, the backend rejects it with `409 Conflict`.
4. **Duplicate Event Suppression**:
   * Click **Simulate** again with the exact same event.
   * Verify the feedback alert states: *"Duplicate condition event detected... Skipped re-processing without duplicate side effects."*
5. **Reset Simulation**:
   * Click the reset button (counter-clockwise icon) to clear all blocked edges and reopen all demo shelters.

