// Enterprise Disaster Management Operations Platform - EOC Control Center
// Flood Rescue & Resource Allocation System

document.addEventListener("DOMContentLoaded", () => {
    // 1. Initialize Global Navigation Shortcuts & Tab Bindings
    initNavigationShortcuts();

    // 2. Load Situational Awareness & Operational Metrics
    loadDashboardOverview();
    loadZones();

    const refreshBtn = document.getElementById("btn-refresh-zones");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", () => {
            loadZones();
            loadDashboardOverview();
        });
    }

    // 3. Emergency Intake & Dynamic Subtypes
    populateZoneDropdown();
    initNeedCheckboxes();
    initFormReset();
    initReportFormSubmission();
    initAnotherReportButton();

    // 4. Priority Queue, Review Queue, and Request Explorer
    initQueueDisplay();
    initReviewQueue();
    initRequestExplorer();

    // 5. Specialized Operations Views
    initRescueOperations();
    initSuppliesLogistics();

    // 6. Request Detail & Audit History Modal
    initRequestDetailModal();
});

/**
 * Initializes navigation shortcuts and tab-switch listeners for instant operational updates
 */
function initNavigationShortcuts() {
    // Quick Intake button in top enterprise bar
    const quickIntakeBtn = document.getElementById("btn-quick-intake");
    if (quickIntakeBtn) {
        quickIntakeBtn.addEventListener("click", () => {
            switchNavTab("tab-intake");
        });
    }

    // Dashboard jump buttons
    const dashQueueBtn = document.getElementById("btn-dash-open-queue");
    if (dashQueueBtn) {
        dashQueueBtn.addEventListener("click", () => {
            switchNavTab("tab-queue");
        });
    }

    const dashRescueBtn = document.getElementById("btn-dash-open-rescue");
    if (dashRescueBtn) {
        dashRescueBtn.addEventListener("click", () => {
            switchNavTab("tab-rescue");
        });
    }

    const dashSuppliesBtn = document.getElementById("btn-dash-open-supplies");
    if (dashSuppliesBtn) {
        dashSuppliesBtn.addEventListener("click", () => {
            switchNavTab("tab-supplies");
        });
    }

    // Tab-shown event bindings
    const tabBindings = [
        { id: "tab-dashboard", handler: loadDashboardOverview },
        { id: "tab-intake", handler: populateZoneDropdown },
        { id: "tab-queue", handler: loadPriorityQueue },
        { id: "tab-review", handler: loadReviewQueue },
        { id: "tab-rescue", handler: loadRescueOperationsView },
        { id: "tab-ops-map", handler: loadOperationsMapView },
        { id: "tab-supplies", handler: loadSuppliesLogisticsView },
        { id: "tab-explorer", handler: loadRequestsExplorer }
    ];

    tabBindings.forEach(({ id, handler }) => {
        const tabEl = document.getElementById(id);
        if (tabEl) {
            tabEl.addEventListener("shown.bs.tab", () => {
                handler();
            });
        }
    });
}

/**
 * Activates a tab programmatically via Bootstrap Tab API
 */
function switchNavTab(tabId) {
    const tabEl = document.getElementById(tabId);
    if (tabEl) {
        const tabInstance = bootstrap.Tab.getOrCreateInstance(tabEl);
        tabInstance.show();
        window.scrollTo({ top: 0, behavior: "smooth" });
    }
}

/**
 * Loads executive operational KPI metrics, live queue preview, sector water levels,
 * and cross-functional summaries from real backend endpoints.
 */
async function loadDashboardOverview() {
    try {
        const [zonesRes, requestsRes, queueRes, reviewRes] = await Promise.allSettled([
            fetch("/api/zones").then(r => r.ok ? r.json() : []),
            fetch("/api/requests").then(r => r.ok ? r.json() : []),
            fetch("/api/queue").then(r => r.ok ? r.json() : []),
            fetch("/api/requests/review").then(r => r.ok ? r.json() : [])
        ]);

        const zones = zonesRes.status === "fulfilled" && Array.isArray(zonesRes.value) ? zonesRes.value : [];
        const requests = requestsRes.status === "fulfilled" && Array.isArray(requestsRes.value) ? requestsRes.value : [];
        const queue = queueRes.status === "fulfilled" && Array.isArray(queueRes.value) ? queueRes.value : [];
        const review = reviewRes.status === "fulfilled" && Array.isArray(reviewRes.value) ? reviewRes.value : [];

        // 1. KPI Statistics Cards
        const kpiTotal = document.getElementById("kpi-total-requests");
        const kpiCritHigh = document.getElementById("kpi-critical-high");
        const kpiReview = document.getElementById("kpi-pending-review");
        const kpiQueue = document.getElementById("kpi-queued-dispatch");
        const kpiZones = document.getElementById("kpi-active-zones");

        if (kpiTotal) kpiTotal.textContent = String(requests.length);
        if (kpiQueue) kpiQueue.textContent = String(queue.length);
        if (kpiReview) kpiReview.textContent = String(review.length);
        if (kpiZones) kpiZones.textContent = String(zones.length);

        const critHighCount = requests.filter(r => r.severity === "CRITICAL" || r.severity === "HIGH").length;
        if (kpiCritHigh) kpiCritHigh.textContent = String(critHighCount);

        // 2. Dashboard Priority Queue Table (Top 5 Ranked)
        const dashQueueTbody = document.getElementById("dash-queue-tbody");
        if (dashQueueTbody) {
            dashQueueTbody.innerHTML = "";
            if (queue.length === 0) {
                dashQueueTbody.innerHTML = `
                    <tr>
                        <td colspan="8" class="text-center py-4 text-muted">
                            <i class="bi bi-info-circle me-1"></i>Priority dispatch queue is empty.
                        </td>
                    </tr>
                `;
            } else {
                const topQueue = queue.slice(0, 5);
                topQueue.forEach((item, index) => {
                    const row = document.createElement("tr");
                    const sevBadge = item.severity
                        ? `<span class="badge badge-severity-${item.severity}">${escapeHtml(item.severity)}</span>`
                        : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;
                    const dangerBadge = item.immediateDanger
                        ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                        : `<span class="badge bg-light text-muted border">NO</span>`;

                    row.innerHTML = `
                        <td class="text-center fw-bold text-primary">#${index + 1}</td>
                        <td class="fw-bold font-monospace">#${escapeHtml(item.requestId)}</td>
                        <td><span class="badge bg-light text-dark border">${escapeHtml(item.requestTypeLabel || item.requestType || '-')}</span></td>
                        <td>${sevBadge}</td>
                        <td>${dangerBadge}</td>
                        <td class="fw-semibold">${escapeHtml(item.peopleAffected || 0)}</td>
                        <td>${escapeHtml(item.zoneName || (item.zoneId ? 'Zone #' + item.zoneId : '-'))}</td>
                        <td class="text-center">
                            <button type="button" class="btn btn-sm btn-outline-primary py-0 px-2 btn-view-request" data-id="${escapeHtml(item.requestId)}">
                                View
                            </button>
                        </td>
                    `;
                    dashQueueTbody.appendChild(row);
                });
            }
        }

        // 3. Cross-Functional Status Summaries
        // A. Rescue & Evacuation
        const rescueReqs = requests.filter(r => r.requestType === "RESCUE" || r.requestType === "EVACUATION");
        let immediateDangerPeople = 0;
        let evacChildren = 0;
        let evacElderly = 0;
        let blockedAccessIncidents = 0;

        rescueReqs.forEach(r => {
            const spec = r.specificDetails || "";
            if (r.requestType === "RESCUE") {
                const dangerMatch = spec.match(/Immediate Danger:\s*(\d+)/);
                if (dangerMatch) {
                    immediateDangerPeople += parseInt(dangerMatch[1], 10);
                } else if (r.immediateDanger) {
                    immediateDangerPeople += (r.peopleAffected || 0);
                }
            } else if (r.requestType === "EVACUATION") {
                const childMatch = spec.match(/Children:\s*(\d+)/);
                const elderMatch = spec.match(/Elderly:\s*(\d+)/);
                if (childMatch) evacChildren += parseInt(childMatch[1], 10);
                if (elderMatch) evacElderly += parseInt(elderMatch[1], 10);
            }

            if (spec.includes("Access: BLOCKED") || spec.includes("Access: DIFFICULT")) {
                blockedAccessIncidents++;
            }
        });

        const dashRescueBadge = document.getElementById("dash-rescue-badge");
        const dashRescueDanger = document.getElementById("dash-rescue-danger-count");
        const dashEvacChildren = document.getElementById("dash-evac-children-count");
        const dashEvacElderly = document.getElementById("dash-evac-elderly-count");
        const dashEvacVuln = document.getElementById("dash-evac-vulnerable-count");
        const dashAccessBlocked = document.getElementById("dash-access-blocked-count");

        if (dashRescueBadge) dashRescueBadge.textContent = `${rescueReqs.length} requests`;
        if (dashRescueDanger) dashRescueDanger.textContent = `${immediateDangerPeople} persons`;
        if (dashEvacChildren) dashEvacChildren.textContent = `${evacChildren} children`;
        if (dashEvacElderly) dashEvacElderly.textContent = `${evacElderly} persons`;
        if (dashEvacVuln) dashEvacVuln.textContent = `${evacChildren + evacElderly} persons`;
        if (dashAccessBlocked) dashAccessBlocked.textContent = `${blockedAccessIncidents} incidents`;

        // B. Supplies & Logistics
        const supplyReqs = requests.filter(r => r.requestType === "FOOD" || r.requestType === "WATER" || r.requestType === "MEDICAL");
        let totalFoodPackets = 0;
        let totalWaterLitres = 0;
        let totalMedKits = 0;
        let totalCriticalPatients = 0;
        let totalNonCriticalPatients = 0;

        supplyReqs.forEach(r => {
            const spec = r.specificDetails || "";
            if (r.requestType === "FOOD") {
                const foodMatch = spec.match(/Food Packets:\s*(\d+)/);
                if (foodMatch) totalFoodPackets += parseInt(foodMatch[1], 10);
            } else if (r.requestType === "WATER") {
                const waterMatch = spec.match(/Clean Water:\s*([\d.]+)/);
                if (waterMatch) totalWaterLitres += parseFloat(waterMatch[1]);
            } else if (r.requestType === "MEDICAL") {
                const critMatch = spec.match(/Critical Patients:\s*(\d+)/);
                if (critMatch) totalCriticalPatients += parseInt(critMatch[1], 10);

                const ptsMatch = spec.match(/Patients:\s*(\d+)/);
                if (ptsMatch) totalNonCriticalPatients += parseInt(ptsMatch[1], 10);

                const medMatch = spec.match(/Kits Needed:\s*(\d+)/);
                if (medMatch) totalMedKits += parseInt(medMatch[1], 10);
            }
        });

        const dashSupplyBadge = document.getElementById("dash-supply-badge");
        const dashFoodTotal = document.getElementById("dash-food-packets-total");
        const dashWaterTotal = document.getElementById("dash-water-litres-total");
        const dashMedTotal = document.getElementById("dash-med-kits-total");
        const dashMedCritical = document.getElementById("dash-med-critical-total");
        const dashMedPatients = document.getElementById("dash-med-patients-total");

        if (dashSupplyBadge) dashSupplyBadge.textContent = `${supplyReqs.length} requests`;
        if (dashFoodTotal) dashFoodTotal.textContent = `${totalFoodPackets} pkts`;
        if (dashWaterTotal) dashWaterTotal.textContent = `${totalWaterLitres.toFixed(0)} L`;
        if (dashMedTotal) dashMedTotal.textContent = `${totalMedKits} kits`;
        if (dashMedCritical) dashMedCritical.textContent = `${totalCriticalPatients} critical`;
        if (dashMedPatients) dashMedPatients.textContent = `${totalNonCriticalPatients} non-critical`;

        // C. Dynamic Operations & Anomalies
        const mlFallbacks = requests.filter(r => r.reviewRequired).length;
        const dangerAlerts = requests.filter(r => r.immediateDanger).length;
        const unassessedCount = requests.filter(r => !r.severity && r.status === "NEW").length;
        const totalAnomalies = mlFallbacks + dangerAlerts + unassessedCount;

        const dashAnomaliesBadge = document.getElementById("dash-anomalies-badge");
        const dashMlFallbacks = document.getElementById("dash-ml-fallbacks-total");
        const dashDangerAlerts = document.getElementById("dash-danger-alerts-total");

        if (dashAnomaliesBadge) dashAnomaliesBadge.textContent = `${totalAnomalies} alerts`;
        if (dashMlFallbacks) dashMlFallbacks.textContent = `${mlFallbacks} flagged`;
        if (dashDangerAlerts) dashDangerAlerts.textContent = `${dangerAlerts} active`;

    } catch (err) {
        console.warn("loadDashboardOverview error:", err);
    }
}

/**
 * Fetch and render configured flood zones in the Dashboard and Overview tables
 */
async function loadZones() {
    const loadingElem = document.getElementById("zones-loading");
    const listElem = document.getElementById("zones-list");
    const errorElem = document.getElementById("zones-error");
    const dashZonesTbody = document.getElementById("dash-zones-tbody");
    const kpiZonesElem = document.getElementById("kpi-active-zones");

    if (loadingElem) loadingElem.classList.remove("d-none");
    if (listElem) {
        listElem.classList.add("d-none");
        listElem.innerHTML = "";
    }
    if (errorElem) errorElem.classList.add("d-none");
    if (dashZonesTbody) dashZonesTbody.innerHTML = "";

    try {
        const response = await fetch("/api/zones");
        if (!response.ok) {
            throw new Error(`Server returned HTTP ${response.status}`);
        }
        const zones = await response.json();

        if (loadingElem) loadingElem.classList.add("d-none");

        if (kpiZonesElem && Array.isArray(zones)) {
            kpiZonesElem.textContent = String(zones.length);
        }

        if (!zones || zones.length === 0) {
            if (dashZonesTbody) {
                dashZonesTbody.innerHTML = `<tr><td colspan="4" class="text-center py-3 text-muted">No flood zones configured yet.</td></tr>`;
            }
            if (listElem) {
                listElem.innerHTML = `<div class="col-12 text-muted small">No flood zones configured yet.</div>`;
                listElem.classList.remove("d-none");
            }
            return;
        }

        if (dashZonesTbody) {
            dashZonesTbody.innerHTML = "";
            zones.forEach(zone => {
                const riskBadgeClass = `zone-badge-${zone.riskLevel || 'MEDIUM'}`;
                const waterLvl = typeof zone.waterLevel === 'number' ? zone.waterLevel.toFixed(1) : '0.0';
                const gaugePercent = Math.min(100, Math.max(5, (parseFloat(waterLvl) / 5.0) * 100));
                let gaugeClass = "bg-primary";
                if (zone.riskLevel === 'CRITICAL' || parseFloat(waterLvl) >= 3.5) gaugeClass = "bg-danger";
                else if (zone.riskLevel === 'HIGH' || parseFloat(waterLvl) >= 2.5) gaugeClass = "bg-warning";

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td>
                        <div class="fw-bold text-dark">${escapeHtml(zone.zoneName)}</div>
                        <span class="text-muted" style="font-size: 0.75rem;">Sector ID: #${escapeHtml(zone.zoneId)}</span>
                    </td>
                    <td>
                        <span class="badge ${riskBadgeClass} px-2 py-1">${escapeHtml(zone.riskLevel || 'MEDIUM')}</span>
                    </td>
                    <td style="min-width: 140px;">
                        <div class="d-flex align-items-center gap-2">
                            <span class="fw-semibold text-dark">${waterLvl}m</span>
                            <div class="progress flex-grow-1" style="height: 6px;">
                                <div class="progress-bar ${gaugeClass}" role="progressbar" style="width: ${gaugePercent}%"></div>
                            </div>
                        </div>
                    </td>
                    <td class="text-end fw-semibold text-dark">
                        ${zone.population ? zone.population.toLocaleString() : '0'}
                    </td>
                `;
                dashZonesTbody.appendChild(tr);
            });
        }

        if (listElem) {
            zones.forEach(zone => {
                const riskClass = `zone-badge-${zone.riskLevel || 'MEDIUM'}`;
                const col = document.createElement("div");
                col.className = "col-md-6";
                col.innerHTML = `
                    <div class="p-3 border rounded bg-white d-flex justify-content-between align-items-center">
                        <div>
                            <div class="fw-bold small text-dark">${escapeHtml(zone.zoneName)}</div>
                            <span class="text-muted" style="font-size: 0.75rem;">Zone ID: #${zone.zoneId}</span>
                        </div>
                        <span class="badge ${riskClass} px-2 py-1 small">${escapeHtml(zone.riskLevel)}</span>
                    </div>
                `;
                listElem.appendChild(col);
            });
            listElem.classList.remove("d-none");
        }
    } catch (err) {
        console.warn("Zone fetch error:", err);
        if (loadingElem) loadingElem.classList.add("d-none");
        if (errorElem) {
            errorElem.classList.remove("d-none");
            errorElem.textContent = `Unable to load flood zones: ${err.message || "Network error"}`;
        }
    }
}

/**
 * ============================================================================
 * RESCUE & EVACUATION OPERATIONS MODULE (Phase 6)
 * Real-time tactical planning, multi-objective optimization, two-phase approval,
 * mission stage tracking, and partial evacuation trip accounting.
 * ============================================================================
 */
let currentRescuePlanResult = null;
let currentRescueRequestId = null;
let currentRescueMissionId = null;
let currentMissionRemaining = 0;
let currentRevisedPlanId = null;

let shelterNameMap = {
    "SHELTER-1": "[DEMO DATA] North Civic Arena Triage Center",
    "SHELTER-2": "[DEMO DATA] Central High School Fieldhouse",
    "SHELTER-3": "[DEMO DATA] South Highland Relief Complex",
    "SHELTER-4": "[DEMO DATA] East Bay Community Center"
};

function initRescueOperations() {
    const refreshBtn = document.getElementById("btn-refresh-rescue-view");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", () => {
            loadRescueOperationsView();
        });
    }

    const toggleResourcesBtn = document.getElementById("btn-toggle-rescue-resources");
    const closeResourcesBtn = document.getElementById("btn-close-rescue-resources");
    const resourcesDrawer = document.getElementById("rescue-demo-resources-drawer");
    if (toggleResourcesBtn && resourcesDrawer) {
        toggleResourcesBtn.addEventListener("click", () => {
            const isHidden = resourcesDrawer.classList.contains("d-none");
            if (isHidden) {
                resourcesDrawer.classList.remove("d-none");
                loadDemoResources();
            } else {
                resourcesDrawer.classList.add("d-none");
            }
        });
    }
    if (closeResourcesBtn && resourcesDrawer) {
        closeResourcesBtn.addEventListener("click", () => {
            resourcesDrawer.classList.add("d-none");
        });
    }

    const closePlanningBtn = document.getElementById("btn-close-planning-workspace");
    const planningWorkspace = document.getElementById("rescue-planning-workspace");
    if (closePlanningBtn && planningWorkspace) {
        closePlanningBtn.addEventListener("click", () => {
            planningWorkspace.classList.add("d-none");
        });
    }

    const closeMissionBtn = document.getElementById("btn-close-mission-workspace");
    if (closeMissionBtn) {
        closeMissionBtn.addEventListener("click", () => {
            const missionWs = document.getElementById("rescue-mission-workspace");
            if (missionWs) missionWs.classList.add("d-none");
        });
    }

    // Recommended plan action buttons (Approve / Reject)
    const approveRecBtn = document.getElementById("btn-approve-recommended-plan");
    if (approveRecBtn) {
        approveRecBtn.addEventListener("click", () => {
            const planId = approveRecBtn.getAttribute("data-plan-id");
            if (planId) approveRescuePlan(planId);
        });
    }

    const rejectRecBtn = document.getElementById("btn-reject-recommended-plan");
    if (rejectRecBtn) {
        rejectRecBtn.addEventListener("click", () => {
            const planId = rejectRecBtn.getAttribute("data-plan-id");
            if (planId) rejectRescuePlan(planId);
        });
    }

    const btnRecalculateRescue = document.getElementById("btn-recalculate-rescue-route");
    if (btnRecalculateRescue) {
        btnRecalculateRescue.addEventListener("click", () => {
            if (currentRescueRequestId) {
                planRescue(currentRescueRequestId);
            }
        });
    }

    // Mission milestone stage action buttons
    const btnDispatch = document.getElementById("btn-stage-dispatch");
    if (btnDispatch) {
        btnDispatch.addEventListener("click", () => {
            if (!currentRescueMissionId || btnDispatch.disabled) return;
            advanceMissionStage(currentRescueMissionId, "dispatch");
        });
    }
    const btnArrived = document.getElementById("btn-stage-arrived");
    if (btnArrived) {
        btnArrived.addEventListener("click", () => {
            if (!currentRescueMissionId || btnArrived.disabled) return;
            advanceMissionStage(currentRescueMissionId, "arrived");
        });
    }
    const btnStartEvac = document.getElementById("btn-stage-start-evac");
    if (btnStartEvac) {
        btnStartEvac.addEventListener("click", () => {
            if (!currentRescueMissionId || btnStartEvac.disabled) return;
            advanceMissionStage(currentRescueMissionId, "start_evac");
        });
    }
    const btnArrivedShelter = document.getElementById("btn-stage-arrived-shelter");
    if (btnArrivedShelter) {
        btnArrivedShelter.addEventListener("click", () => {
            if (!currentRescueMissionId || btnArrivedShelter.disabled) return;
            advanceMissionStage(currentRescueMissionId, "arrived_shelter");
        });
    }
    const btnConfirmComp = document.getElementById("btn-stage-confirm-completion");
    if (btnConfirmComp) {
        btnConfirmComp.addEventListener("click", () => {
            if (!currentRescueMissionId || btnConfirmComp.disabled) return;

            // Requirement 1: Show warning with the number remaining and require confirmation
            if (currentMissionRemaining > 0) {
                const confirmed = confirm(
                    `Warning: ${currentMissionRemaining} people still remain in the flood zone!\n\n` +
                    `Completing this mission will release assigned resources, but the emergency request will remain IN_PROGRESS until a subsequent rescue mission is planned and deployed for the remaining individuals.\n\n` +
                    `Do you want to confirm mission completion?`
                );
                if (!confirmed) {
                    return; // Operator declined confirmation
                }
            }

            advanceMissionStage(currentRescueMissionId, "confirm_completion");
        });
    }

    // Evacuation trip record submission
    const evacTripForm = document.getElementById("form-record-evac-trip");
    if (evacTripForm) {
        evacTripForm.addEventListener("submit", handleRecordEvacuationTrip);
    }

    // Event delegation on tactical table for "Plan Rescue"
    const tbody = document.getElementById("rescue-view-tbody");
    if (tbody) {
        tbody.addEventListener("click", (e) => {
            const planBtn = e.target.closest(".btn-plan-rescue");
            if (planBtn) {
                const reqId = planBtn.getAttribute("data-id");
                if (reqId) planRescue(reqId);
            }
        });
    }

    // Event delegation on alternatives list for approving an alternative plan
    const altList = document.getElementById("alt-plans-list");
    if (altList) {
        altList.addEventListener("click", (e) => {
            const appAltBtn = e.target.closest(".btn-approve-alt-plan");
            if (appAltBtn) {
                const planId = appAltBtn.getAttribute("data-plan-id");
                if (planId) approveRescuePlan(planId);
            }
        });
    }

    // Phase 5: Dynamic Replanning & Condition Simulation controls [DEMO DATA]
    const simTypeSelect = document.getElementById("sim-event-type");
    if (simTypeSelect) {
        simTypeSelect.addEventListener("change", updateSimTargetOptions);
        updateSimTargetOptions();
    }

    const btnTriggerSim = document.getElementById("btn-trigger-condition-sim");
    if (btnTriggerSim) {
        btnTriggerSim.addEventListener("click", handleSimulateConditionChange);
    }

    const btnResetSim = document.getElementById("btn-reset-condition-sim");
    if (btnResetSim) {
        btnResetSim.addEventListener("click", handleResetConditionSimulation);
    }

    const btnApproveRevised = document.getElementById("btn-approve-revised-plan");
    if (btnApproveRevised) {
        btnApproveRevised.addEventListener("click", handleApproveRevisedPlan);
    }

    const btnDismissRevised = document.getElementById("btn-dismiss-revised-plan");
    if (btnDismissRevised) {
        btnDismissRevised.addEventListener("click", () => {
            const revisedContainer = document.getElementById("rescue-revised-plan-container");
            if (revisedContainer) revisedContainer.classList.add("d-none");
        });
    }
}

function updateSimTargetOptions() {
    const typeSelect = document.getElementById("sim-event-type");
    const targetSelect = document.getElementById("sim-event-target");
    const reasonInput = document.getElementById("sim-event-reason");
    if (!typeSelect || !targetSelect) return;

    const val = typeSelect.value;
    if (val === "ROUTE_BLOCKED") {
        targetSelect.innerHTML = `
            <option value="Z1-SH1">[Route Edge] Zone A to North Civic Arena (Z1-SH1)</option>
            <option value="Z2-SH1">[Route Edge] Zone B to North Civic Arena (Z2-SH1)</option>
            <option value="Z2-SH2">[Route Edge] Zone B to Central High School (Z2-SH2)</option>
            <option value="Z3-SH2">[Route Edge] Zone C to Central High School (Z3-SH2)</option>
            <option value="Z4-SH3">[Route Edge] Zone D to South Highland Relief Complex (Z4-SH3)</option>
            <option value="Z3-SH4">[Route Edge] Zone C to East Bay Community Center (Z3-SH4)</option>
            <option value="Z4-SH4">[Route Edge] Zone D to East Bay Community Center (Z4-SH4)</option>
            <option value="HQ-Z1">[Route Edge] HQ Staging to Zone A (HQ-Z1)</option>
        `;
        if (reasonInput) reasonInput.value = "Heavy debris surge blocking direct water corridor to shelter";
    } else if (val === "SHELTER_CLOSED_OR_FULL") {
        targetSelect.innerHTML = `
            <option value="SHELTER-1">[Shelter] North Civic Arena Triage Center (SHELTER-1)</option>
            <option value="SHELTER-2">[Shelter] Central High School Fieldhouse (SHELTER-2)</option>
            <option value="SHELTER-3">[Shelter] South Highland Relief Complex (SHELTER-3)</option>
            <option value="SHELTER-4">[Shelter] East Bay Community Center (SHELTER-4)</option>
        `;
        if (reasonInput) reasonInput.value = "Destination shelter reached maximum emergency capacity";
    } else if (val === "RESOURCE_UNAVAILABLE") {
        targetSelect.innerHTML = `
            <option value="BOAT-01">[Boat] Zodiac Swift-1 (BOAT-01)</option>
            <option value="BOAT-02">[Boat] Boston Whaler Rescue-2 (BOAT-02)</option>
            <option value="BOAT-03">[Boat] SeaArk Inundation Pro (BOAT-03)</option>
        `;
        if (reasonInput) reasonInput.value = "Outboard propulsion motor failure during field operation";
    }
}

async function handleSimulateConditionChange() {
    const eventType = document.getElementById("sim-event-type")?.value || "ROUTE_BLOCKED";
    const targetEntity = document.getElementById("sim-event-target")?.value || "Z1-SH1";
    const reason = document.getElementById("sim-event-reason")?.value || "Dynamic field condition change alert";
    const feedback = document.getElementById("sim-event-feedback");

    const payload = {
        eventType: eventType,
        source: "[DEMO DATA] TACTICAL_FIELD_REPORT",
        reason: reason,
        affectedRequestId: currentRescueRequestId,
        affectedMissionId: currentRescueMissionId,
        affectedResourceOrShelterId: targetEntity,
        affectedEdgeId: targetEntity
    };

    try {
        const res = await fetch("/api/rescue-operations/simulation/condition-change", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.error || `HTTP ${res.status}`);
        }
        const data = await res.json();

        if (feedback) {
            feedback.classList.remove("d-none");
            if (data.duplicate) {
                feedback.className = "alert alert-secondary small mt-2 py-2";
                feedback.innerHTML = `<i class="bi bi-info-circle me-1"></i>Duplicate condition event detected (Event ID: <code>${escapeHtml(data.eventId)}</code>). Skipped re-processing without duplicate side effects.`;
            } else {
                feedback.className = "alert alert-warning small mt-2 py-2";
                const expiredText = (data.expiredPlanIds && data.expiredPlanIds.length > 0)
                    ? `<br>&bull; Expired unapproved plan(s): <code>${data.expiredPlanIds.map(escapeHtml).join(", ")}</code>`
                    : "";
                const blockedText = (data.blockedMissionIds && data.blockedMissionIds.length > 0)
                    ? `<br>&bull; Blocked active mission(s): <code>${data.blockedMissionIds.map(escapeHtml).join(", ")}</code>`
                    : "";

                feedback.innerHTML = `<i class="bi bi-broadcast me-1"></i><strong>Condition Alert Ingested (${escapeHtml(data.eventType)}):</strong> ${escapeHtml(data.reason || data.message)}` +
                    expiredText + blockedText;
            }
        }

        const revisedContainer = document.getElementById("rescue-revised-plan-container");
        const noFeasibleContainer = document.getElementById("rescue-no-feasible-plan-container");

        if (data.revisedPlan) {
            currentRevisedPlanId = data.revisedPlan.planId;
            const summary = document.getElementById("revised-plan-reason-summary");
            if (summary) {
                summary.innerHTML = `<strong>Reason for Revision:</strong> ${escapeHtml(data.reason || data.revisedPlan.revisionReason || "Environmental condition change")} ` +
                    `<span class="badge bg-secondary ms-2 font-monospace">Supersedes: ${escapeHtml(data.revisedPlan.supersedesPlanId || "PREVIOUS")}</span>`;
            }

            const card = document.getElementById("revised-plan-details-card");
            if (card) {
                const rp = data.revisedPlan;
                card.innerHTML = `
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <span class="fw-bold font-monospace text-primary">${escapeHtml(rp.planId)}</span>
                        <span class="badge bg-warning text-dark font-monospace">REVISED PROPOSAL</span>
                    </div>
                    <div class="row g-2 small text-dark mb-2">
                        <div class="col-sm-4"><strong>Assigned Boat:</strong> ${escapeHtml(rp.boatName || rp.boatId)} (Cap: ${rp.boatCapacity})</div>
                        <div class="col-sm-4"><strong>Rescue Crew:</strong> ${escapeHtml(rp.teamName || rp.teamId)}</div>
                        <div class="col-sm-4"><strong>Destination Shelter:</strong> <span class="badge bg-success-subtle text-success border border-success-subtle">${escapeHtml(rp.destinationShelterName || rp.destinationShelterId)}</span></div>
                        <div class="col-sm-6"><strong>Updated Route:</strong> ${escapeHtml(rp.routeDescription || "Alternative safe corridor")}</div>
                        <div class="col-sm-6"><strong>ETA / Schedule:</strong> ~${Math.round(rp.estimatedResponseTimeMinutes || 0)} min (${rp.tripsNeeded || 1} trip(s))</div>
                    </div>
                    <div class="alert alert-light border small text-muted py-2 mb-0">
                        <i class="bi bi-shield-exclamation me-1 text-warning"></i>
                        Notice: Old plan resources remain held until you click <strong>Approve Revised Plan & Resume Mission</strong>. Operator confirmation releases previous resources, updates the mission corridor, and resumes the operation.
                    </div>
                `;
            }
            if (revisedContainer) {
                revisedContainer.classList.remove("d-none");
                revisedContainer.scrollIntoView({ behavior: "smooth", block: "start" });
            }
            if (noFeasibleContainer) noFeasibleContainer.classList.add("d-none");
        } else if (data.noFeasiblePlan) {
            currentRevisedPlanId = null;
            if (revisedContainer) revisedContainer.classList.add("d-none");
            if (noFeasibleContainer) {
                noFeasibleContainer.classList.remove("d-none");
                const reasonP = document.getElementById("rescue-no-feasible-plan-reason");
                if (reasonP) {
                    reasonP.textContent = data.noFeasibleReason || "All candidate evacuation routes, shelters, and boats fail operational constraints under current conditions.";
                }
                noFeasibleContainer.scrollIntoView({ behavior: "smooth", block: "start" });
            }
        }

        // Refresh request queue and missions to reflect BLOCKED status
        await loadRescueOperationsView();

    } catch (err) {
        alert("Condition simulation error: " + err.message);
    }
}

async function handleApproveRevisedPlan() {
    if (!currentRevisedPlanId) {
        alert("No revised plan proposal pending approval.");
        return;
    }

    try {
        const res = await fetch(`/api/rescue-operations/plans/${encodeURIComponent(currentRevisedPlanId)}/approve-revised?actor=TACTICAL_COMMANDER`, {
            method: "POST"
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.error || `HTTP ${res.status}`);
        }

        const approved = await res.json();
        alert(`Revised Plan ${approved.planId} approved successfully!\n\nOld plan resources released, new corridor activated, and field mission resumed.`);

        const revisedContainer = document.getElementById("rescue-revised-plan-container");
        if (revisedContainer) revisedContainer.classList.add("d-none");
        currentRevisedPlanId = null;

        await loadRescueOperationsView();

    } catch (err) {
        alert("Failed to approve revised plan: " + err.message);
    }
}

async function handleResetConditionSimulation() {
    try {
        const res = await fetch("/api/rescue-operations/simulation/reset", {
            method: "POST"
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);

        const feedback = document.getElementById("sim-event-feedback");
        if (feedback) {
            feedback.className = "alert alert-success small mt-2 py-2";
            feedback.innerHTML = `<i class="bi bi-check-circle me-1"></i>Simulation environment reset. All temporary route blocks and shelter closures cleared.`;
        }

        const revisedContainer = document.getElementById("rescue-revised-plan-container");
        if (revisedContainer) revisedContainer.classList.add("d-none");
        const noFeasibleContainer = document.getElementById("rescue-no-feasible-plan-container");
        if (noFeasibleContainer) noFeasibleContainer.classList.add("d-none");
        currentRevisedPlanId = null;

        await loadRescueOperationsView();

    } catch (err) {
        alert("Failed to reset simulation: " + err.message);
    }
}

async function loadRescueOperationsView() {
    const loading = document.getElementById("rescue-view-loading");
    const empty = document.getElementById("rescue-view-empty");
    const tbody = document.getElementById("rescue-view-tbody");
    if (!tbody) return;

    if (loading) loading.classList.remove("d-none");
    if (empty) empty.classList.add("d-none");
    tbody.innerHTML = "";

    try {
        const res = await fetch("/api/rescue-operations/requests");
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const rescueReqs = await res.json();

        if (loading) loading.classList.add("d-none");

        if (!Array.isArray(rescueReqs) || rescueReqs.length === 0) {
            if (empty) empty.classList.remove("d-none");
            return;
        }

        rescueReqs.forEach(req => {
            const row = document.createElement("tr");
            const sevBadge = req.severity
                ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
                : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;
            const dangerBadge = req.immediateDanger
                ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                : `<span class="badge bg-light text-muted border">NO</span>`;
            const typeBadge = req.requestType === "RESCUE"
                ? `<span class="badge bg-danger-subtle text-danger border border-danger-subtle"><i class="bi bi-life-preserver me-1"></i>RESCUE</span>`
                : `<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle"><i class="bi bi-people-fill me-1"></i>EVACUATION</span>`;

            const orig = (req.originalPeople !== undefined && req.originalPeople !== null) ? req.originalPeople : req.peopleAffected;
            const deliv = req.deliveredPeople || 0;
            const rem = (req.remainingPeople !== undefined && req.remainingPeople !== null) ? req.remainingPeople : Math.max(0, orig - deliv);

            const isResolved = req.status === "RESOLVED";
            const peopleDisplay = `
                <div class="fw-bold fs-6">${escapeHtml(orig)}</div>
                <div class="tiny text-success"><i class="bi bi-check2-circle me-1"></i>${escapeHtml(deliv)} delivered</div>
                <div class="tiny ${rem > 0 ? 'text-danger fw-semibold' : 'text-muted'}"><i class="bi bi-clock me-1"></i>${escapeHtml(rem)} remaining</div>
            `;

            const actionButtons = isResolved
                ? `<button type="button" class="btn btn-sm btn-outline-success me-1 disabled" disabled title="Request is fully evacuated and resolved">
                       <i class="bi bi-check2-all me-1"></i>Evacuated
                   </button>
                   <button type="button" class="btn btn-sm btn-outline-secondary btn-view-request" data-id="${escapeHtml(req.requestId)}">View</button>`
                : `<button type="button" class="btn btn-sm btn-danger btn-plan-rescue me-1" data-id="${escapeHtml(req.requestId)}">
                       <i class="bi bi-compass me-1"></i>Plan Rescue
                   </button>
                   <button type="button" class="btn btn-sm btn-outline-secondary btn-view-request" data-id="${escapeHtml(req.requestId)}">View</button>`;

            row.innerHTML = `
                <td class="fw-bold font-monospace">#${escapeHtml(req.requestId)}</td>
                <td>${typeBadge}</td>
                <td>${sevBadge}</td>
                <td><span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span></td>
                <td>${dangerBadge}</td>
                <td class="text-nowrap">${peopleDisplay}</td>
                <td>${escapeHtml(req.zoneName || (req.zoneId ? 'Zone #' + req.zoneId : '-'))}</td>
                <td class="small">${escapeHtml(req.specificDetails || req.description || '-')}</td>
                <td class="text-center">
                    ${actionButtons}
                </td>
            `;
            tbody.appendChild(row);
        });

        // Concurrently check active missions and refresh available shelters in trip form
        loadActiveRescueMissions();
        loadDemoResources();

    } catch (err) {
        if (loading) loading.classList.add("d-none");
        tbody.innerHTML = `<tr><td colspan="9" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Unable to load tactical rescue requests: ${escapeHtml(err.message)}</td></tr>`;
    }
}

/**
 * Generates candidate rescue plans and displays assessment intelligence with explicit "Unknown" values
 */
async function planRescue(requestId) {
    if (!requestId) return;

    // Do not plan rescue if request is already resolved
    try {
        const checkRes = await fetch(`/api/requests/${encodeURIComponent(requestId)}`);
        if (checkRes.ok) {
            const reqData = await checkRes.json();
            if (reqData.status === "RESOLVED") {
                alert(`Request #${requestId} is already fully evacuated and RESOLVED.`);
                const ws = document.getElementById("rescue-planning-workspace");
                if (ws) ws.classList.add("d-none");
                return;
            }
        }
    } catch (e) {
        // proceed if check fails
    }

    // Guard: If request already has an active approved mission, show that mission instead of generating plans
    try {
        const misRes = await fetch(`/api/rescue-operations/missions?requestId=${encodeURIComponent(requestId)}`);
        if (misRes.ok) {
            const missions = await misRes.json();
            if (Array.isArray(missions)) {
                const activeMission = missions.find(m =>
                    m.requestId == requestId &&
                    m.status !== "COMPLETED" &&
                    m.status !== "CANCELLED"
                );
                if (activeMission) {
                    // Close planning workspace if open
                    const ws = document.getElementById("rescue-planning-workspace");
                    if (ws) ws.classList.add("d-none");

                    // Show mission panel with this active mission
                    const missionWs = document.getElementById("rescue-mission-workspace");
                    if (missionWs) {
                        missionWs.classList.remove("d-none");
                        missionWs.scrollIntoView({ behavior: "smooth", block: "start" });
                    }
                    renderActiveMission(activeMission);
                    alert(`Request #${requestId} already has an active approved mission (${activeMission.missionId}) in progress (${activeMission.currentStageLabel || activeMission.status}). Showing active mission panel.`);
                    return;
                }
            }
        }
    } catch (e) {
        console.warn("Could not check active missions before planning:", e);
    }

    currentRescueRequestId = requestId;
    const workspace = document.getElementById("rescue-planning-workspace");
    const targetTitle = document.getElementById("rescue-workspace-target-title");
    if (targetTitle) targetTitle.textContent = `Target: Request #${requestId}`;
    if (workspace) {
        workspace.classList.remove("d-none");
        workspace.scrollIntoView({ behavior: "smooth", block: "start" });
    }

    // Reset fields to "Unknown" placeholder initially
    document.getElementById("plan-assess-people").textContent = "Unknown";
    document.getElementById("plan-assess-injured").textContent = "Unknown";
    document.getElementById("plan-assess-children").textContent = "Unknown";
    document.getElementById("plan-assess-elderly").textContent = "Unknown";
    document.getElementById("plan-assess-depth").textContent = "Unknown";
    document.getElementById("plan-assess-current").textContent = "Unknown";
    document.getElementById("plan-assess-notes").textContent = "Analyzing tactical assessment...";

    try {
        // Fetch tactical assessment
        const assessRes = await fetch(`/api/rescue-operations/assessments/${encodeURIComponent(requestId)}`);
        if (assessRes.ok) {
            const assess = await assessRes.json();
            document.getElementById("plan-assess-version").textContent = assess.version || "1";
            document.getElementById("plan-assess-people").textContent = assess.peopleToRescueDisplay || "Unknown";
            document.getElementById("plan-assess-injured").textContent = assess.criticalMedicalDisplay || assess.injuredDisplay || "Unknown";
            document.getElementById("plan-assess-children").textContent = assess.childrenDisplay || "Unknown";
            document.getElementById("plan-assess-elderly").textContent = assess.elderlyDisplay || "Unknown";
            document.getElementById("plan-assess-depth").textContent = assess.waterDepthDisplay || "Unknown";
            document.getElementById("plan-assess-current").textContent = `${assess.currentSpeedDisplay || "Unknown"} / ${assess.accessDifficultyDisplay || "Unknown"}`;
            document.getElementById("plan-assess-notes").textContent = assess.assessmentNotes || "No specific field hazard notes reported.";
        }

        // Trigger plan optimization with start node depot (Requirement 5)
        const startDepotSelect = document.getElementById("rescue-select-start-depot");
        const startNode = startDepotSelect && startDepotSelect.value ? startDepotSelect.value : "Depot 1";

        const planRes = await fetch(`/api/rescue-operations/plans/generate/${encodeURIComponent(requestId)}?startNode=${encodeURIComponent(startNode)}`, {
            method: "POST"
        });
        if (!planRes.ok) {
            const errData = await planRes.json().catch(() => ({}));
            if (planRes.status === 409 && errData.activeMissionId) {
                const ws = document.getElementById("rescue-planning-workspace");
                if (ws) ws.classList.add("d-none");
                await loadActiveRescueMissions(errData.activeMissionId, requestId);
                const missionWs = document.getElementById("rescue-mission-workspace");
                if (missionWs) {
                    missionWs.classList.remove("d-none");
                    missionWs.scrollIntoView({ behavior: "smooth", block: "start" });
                }
                alert(errData.error || `Request #${requestId} already has an active approved mission (${errData.activeMissionId}). Showing active mission.`);
                return;
            }
            throw new Error(errData.error || `Plan optimization error (HTTP ${planRes.status})`);
        }
        const result = await planRes.json();
        currentRescuePlanResult = result;

        renderOptimizationResult(result);

    } catch (err) {
        alert("Failed to optimize rescue plan: " + err.message);
    }
}

/**
 * Renders plan comparison: recommended plan, alternatives, and rejected candidates with failed constraints
 */
function renderOptimizationResult(result) {
    const noFeasibleAlert = document.getElementById("rescue-no-feasible-plan-alert");
    const noFeasibleText = document.getElementById("rescue-no-feasible-plan-text");
    const feasibleContainer = document.getElementById("rescue-feasible-plans-container");
    const rejectedAccordion = document.getElementById("rescue-rejected-accordion");
    const rejectedCount = document.getElementById("rejected-plans-count");
    const rejectedList = document.getElementById("rejected-plans-list");

    // Clear previous lists
    if (rejectedList) rejectedList.innerHTML = "";

    // 1. Check if NO feasible plan exists (Requirement 3)
    if (!result.feasible || !result.recommendedPlan) {
        if (noFeasibleAlert) noFeasibleAlert.classList.remove("d-none");
        if (noFeasibleText) {
            noFeasibleText.textContent = result.noFeasiblePlanExplanation ||
                "No feasible rescue plan could be generated because all available boats, teams, and destination shelters failed operational safety constraints.";
        }
        if (feasibleContainer) feasibleContainer.classList.add("d-none");

        // Render rejected candidates
        renderRejectedPlans(result.rejectedPlans);
        return;
    }

    // 2. Feasible plan exists
    if (noFeasibleAlert) noFeasibleAlert.classList.add("d-none");
    if (feasibleContainer) feasibleContainer.classList.remove("d-none");

    const rec = result.recommendedPlan;
    document.getElementById("rec-plan-id").textContent = rec.planId || "PLAN-REC";
    document.getElementById("rec-plan-boat").textContent = rec.boatName || "Boat Unit";
    document.getElementById("rec-plan-boat-sub").textContent = `Capacity: ${rec.boatCapacity} | Gear: ${(rec.requiredEquipment || []).join(", ") || "Standard"}`;
    document.getElementById("rec-plan-team").textContent = rec.teamName || "Rescue Team";
    document.getElementById("rec-plan-team-sub").textContent = `Team ID: ${rec.teamId || "N/A"}`;
    document.getElementById("rec-plan-shelter").textContent = rec.destinationShelterName || "Shelter";
    document.getElementById("rec-plan-shelter-sub").textContent = `Shelter ID: ${rec.destinationShelterId || "N/A"}`;
    document.getElementById("rec-plan-schedule").textContent = `${rec.tripsNeeded} Trip(s) (~${Math.round(rec.estimatedResponseTimeMinutes)} min ETA)`;
    document.getElementById("rec-plan-route").textContent = rec.routeDescription || "Operational corridor";
    document.getElementById("rec-plan-reason").textContent = rec.selectionReason || rec.scoreExplanation || "Optimal balance of response time and safety margin.";
    document.getElementById("rec-plan-score").textContent = (typeof rec.score === 'number') ? rec.score.toFixed(1) : "N/A";
    document.getElementById("rec-plan-score-sub").textContent = rec.scoreExplanation || "Suitability penalty score";

    // Set plan ID on buttons
    document.getElementById("btn-approve-recommended-plan").setAttribute("data-plan-id", rec.planId);
    document.getElementById("btn-reject-recommended-plan").setAttribute("data-plan-id", rec.planId);

    // Render Alternative Feasible Plans
    const altCount = document.getElementById("alt-plans-count");
    const altList = document.getElementById("alt-plans-list");
    const alternatives = result.alternativePlans || [];
    if (altCount) altCount.textContent = alternatives.length;
    if (altList) {
        altList.innerHTML = "";
        if (alternatives.length === 0) {
            altList.innerHTML = `<div class="text-muted small p-2">No other feasible candidates meet constraints.</div>`;
        } else {
            alternatives.forEach(alt => {
                const item = document.createElement("div");
                item.className = "border rounded p-2 mb-2 bg-light";
                item.innerHTML = `
                    <div class="d-flex justify-content-between align-items-center mb-1">
                        <span class="fw-bold font-monospace small">${escapeHtml(alt.planId)}</span>
                        <span class="badge bg-secondary font-monospace">Score: ${(alt.score || 0).toFixed(1)}</span>
                    </div>
                    <div class="row g-1 small text-dark mb-2">
                        <div class="col-sm-4"><strong>Boat:</strong> ${escapeHtml(alt.boatName)} (Cap: ${alt.boatCapacity})</div>
                        <div class="col-sm-4"><strong>Crew:</strong> ${escapeHtml(alt.teamName)}</div>
                        <div class="col-sm-4"><strong>Shelter:</strong> ${escapeHtml(alt.destinationShelterName)}</div>
                        <div class="col-sm-6"><strong>ETA:</strong> ~${Math.round(alt.estimatedResponseTimeMinutes)} min (${alt.tripsNeeded} trip(s))</div>
                        <div class="col-sm-6 text-muted tiny">${escapeHtml(alt.routeDescription)}</div>
                    </div>
                    <div class="d-flex justify-content-end">
                        <button type="button" class="btn btn-sm btn-outline-success btn-approve-alt-plan" data-plan-id="${escapeHtml(alt.planId)}">
                            <i class="bi bi-check2 me-1"></i>Approve This Alternative
                        </button>
                    </div>
                `;
                altList.appendChild(item);
            });
        }
    }

    // Render Rejected Plans with Failed Constraints
    renderRejectedPlans(result.rejectedPlans);
}

function renderRejectedPlans(rejectedPlans) {
    const rejectedCount = document.getElementById("rejected-plans-count");
    const rejectedList = document.getElementById("rejected-plans-list");
    const rejected = rejectedPlans || [];
    if (rejectedCount) rejectedCount.textContent = rejected.length;
    if (!rejectedList) return;
    rejectedList.innerHTML = "";

    if (rejected.length === 0) {
        rejectedList.innerHTML = `<div class="text-muted small p-2">No candidate plans were rejected.</div>`;
        return;
    }

    rejected.forEach(rej => {
        const item = document.createElement("div");
        item.className = "border-bottom py-2 small";

        const failedList = (rej.failedConstraintExplanations && rej.failedConstraintExplanations.length > 0)
            ? rej.failedConstraintExplanations.map(exp => `<li class="text-danger fw-semibold"><i class="bi bi-x-circle me-1"></i>${escapeHtml(exp)}</li>`).join("")
            : `<li class="text-danger">${escapeHtml(rej.rejectionReason || "Failed operational parameters")}</li>`;

        item.innerHTML = `
            <div class="d-flex justify-content-between align-items-center mb-1">
                <span class="font-monospace text-muted tiny">${escapeHtml(rej.planId || "CANDIDATE")}</span>
                <span class="badge bg-danger-subtle text-danger border border-danger-subtle">INSUFFICIENT CONSTRAINTS</span>
            </div>
            <div class="row g-1 text-dark mb-1">
                <div class="col-sm-4 text-truncate"><strong>Boat:</strong> ${escapeHtml(rej.boatName)}</div>
                <div class="col-sm-4 text-truncate"><strong>Crew:</strong> ${escapeHtml(rej.teamName)}</div>
                <div class="col-sm-4 text-truncate"><strong>Shelter:</strong> ${escapeHtml(rej.destinationShelterName)}</div>
            </div>
            <ul class="mb-0 ps-3 tiny">
                ${failedList}
            </ul>
        `;
        rejectedList.appendChild(item);
    });
}

/**
 * Approves a candidate rescue plan and transitions request to ASSIGNED
 */
async function approveRescuePlan(planId) {
    try {
        const res = await fetch(`/api/rescue-operations/plans/${encodeURIComponent(planId)}/approve?actor=INCIDENT_COMMANDER`, {
            method: "POST"
        });
        if (!res.ok) {
            const errJson = await res.json().catch(() => ({}));
            throw new Error(errJson.error || `HTTP ${res.status}`);
        }
        const approved = await res.json();

        // 1. Close planning workspace
        const planningWorkspace = document.getElementById("rescue-planning-workspace");
        if (planningWorkspace) {
            planningWorkspace.classList.add("d-none");
        }

        // 2. Show mission panel and load the newly created active mission
        const missionWs = document.getElementById("rescue-mission-workspace");
        if (missionWs) {
            missionWs.classList.remove("d-none");
        }
        await loadActiveRescueMissions(null, approved.requestId);

        // 3. Scroll to active mission workspace
        if (missionWs) {
            missionWs.scrollIntoView({ behavior: "smooth", block: "start" });
        }

        // 4. Refresh request queue to show ASSIGNED status without re-running the planner
        await loadRescueOperationsView();

    } catch (err) {
        alert("Failed to approve plan: " + err.message);
    }
}

/**
 * Rejects a candidate rescue plan
 */
async function rejectRescuePlan(planId) {
    try {
        const res = await fetch(`/api/rescue-operations/plans/${encodeURIComponent(planId)}/reject?reason=Rejected+by+Incident+Commander`, {
            method: "POST"
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);

        // If we rejected the recommended plan, hide it and notify
        alert(`Plan ${planId} marked REJECTED.`);
        if (currentRescueRequestId) {
            planRescue(currentRescueRequestId);
        }
    } catch (err) {
        alert("Failed to reject plan: " + err.message);
    }
}

/**
 * Queries and updates active rescue mission workspace
 */
async function loadActiveRescueMissions(targetMissionId = null, targetRequestId = null) {
    const missionWs = document.getElementById("rescue-mission-workspace");
    if (!missionWs) return;

    try {
        let url = "/api/rescue-operations/missions";
        if (targetRequestId) url += `?requestId=${encodeURIComponent(targetRequestId)}`;
        const res = await fetch(url);
        if (!res.ok) return;
        const missions = await res.json();

        if (!Array.isArray(missions) || missions.length === 0) {
            // Keep workspace hidden if no active missions
            if (!currentRescueMissionId) {
                missionWs.classList.add("d-none");
            }
            return;
        }

        // Find targeted mission or active mission
        let missionToRender = null;
        if (targetMissionId) {
            missionToRender = missions.find(m => m.missionId === targetMissionId);
        }
        if (!missionToRender && targetRequestId) {
            missionToRender = missions.slice().reverse().find(m => m.requestId == targetRequestId && m.status !== "COMPLETED" && m.status !== "CANCELLED");
        }
        if (!missionToRender && currentRescueMissionId) {
            missionToRender = missions.find(m => m.missionId === currentRescueMissionId);
        }
        if (!missionToRender) {
            missionToRender = missions.slice().reverse().find(m => m.status !== "COMPLETED" && m.status !== "CANCELLED")
                || missions[missions.length - 1];
        }

        if (missionToRender) {
            currentRescueMissionId = missionToRender.missionId;
            renderActiveMission(missionToRender);
        }

    } catch (err) {
        console.error("Error loading active rescue missions:", err);
    }
}

function renderActiveMission(mission) {
    const missionWs = document.getElementById("rescue-mission-workspace");
    if (!missionWs) return;
    missionWs.classList.remove("d-none");

    currentRescueMissionId = mission.missionId;
    currentMissionRemaining = (typeof mission.totalPeopleRemaining === "number")
        ? mission.totalPeopleRemaining
        : 0;

    document.getElementById("mission-workspace-subtitle").textContent =
        `Mission ${mission.missionId} for Request #${mission.requestId} (Plan: ${mission.planId})`;

    const statusBadge = document.getElementById("mission-status-badge");
    if (statusBadge) {
        statusBadge.textContent = mission.status || "IN_PROGRESS";
        statusBadge.className = (mission.status === "COMPLETED")
            ? "badge bg-success fs-6 font-monospace"
            : "badge bg-primary fs-6 font-monospace";
    }

    const stageLabel = document.getElementById("mission-current-stage-label");
    if (stageLabel) {
        stageLabel.textContent = mission.currentStageLabel || mission.currentStage || "Plan Approved";
    }

    // Highlight active stage buttons or disable if mission is completed
    updateStageButtons(mission.currentStage, mission.status);

    // Render trip history table with shelter names instead of IDs (Requirement 3)
    const tripsTbody = document.getElementById("mission-trips-tbody");
    if (tripsTbody) {
        const records = mission.evacuationRecords || [];
        if (records.length === 0) {
            tripsTbody.innerHTML = `<tr><td colspan="7" class="text-muted text-center py-2">No evacuation trips recorded yet for this mission.</td></tr>`;
        } else {
            tripsTbody.innerHTML = "";
            records.forEach(rec => {
                const tr = document.createElement("tr");
                const outcomeBadge = (rec.outcomeType === "FULL_EVACUATION")
                    ? `<span class="badge bg-success">FULL EVACUATION</span>`
                    : `<span class="badge bg-warning text-dark">PARTIAL EVACUATION</span>`;

                const shelterDisplayName = rec.destinationShelterName ||
                                           shelterNameMap[rec.destinationShelterId] ||
                                           rec.destinationShelterId ||
                                           'Unknown Shelter';

                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${rec.tripNumber}</td>
                    <td class="fw-bold text-success">${rec.peopleDelivered} safe</td>
                    <td class="fw-bold ${rec.peopleRemaining > 0 ? 'text-danger' : 'text-muted'}">${rec.peopleRemaining} remaining</td>
                    <td class="fw-semibold text-dark">${escapeHtml(shelterDisplayName)}</td>
                    <td>${outcomeBadge}</td>
                    <td class="small">${escapeHtml(rec.incidentNotes || '-')}</td>
                    <td class="tiny text-muted">${rec.recordedAt ? new Date(rec.recordedAt).toLocaleTimeString() : '-'}</td>
                `;
                tripsTbody.appendChild(tr);
            });
        }
    }
}

function updateStageButtons(currentStage, missionStatus) {
    const btnDispatch = document.getElementById("btn-stage-dispatch");
    const btnArrived = document.getElementById("btn-stage-arrived");
    const btnStartEvac = document.getElementById("btn-stage-start-evac");
    const btnArrivedShelter = document.getElementById("btn-stage-arrived-shelter");
    const btnConfirmComp = document.getElementById("btn-stage-confirm-completion");

    const allStageButtons = [btnDispatch, btnArrived, btnStartEvac, btnArrivedShelter, btnConfirmComp];
    const isTerminal = (missionStatus === "COMPLETED" || missionStatus === "CANCELLED" || currentStage === "COMPLETION_CONFIRMED");

    if (isTerminal) {
        allStageButtons.forEach(btn => {
            if (btn) {
                btn.disabled = true;
                btn.classList.add("disabled");
                btn.classList.remove("active");
            }
        });
        if (btnConfirmComp) {
            btnConfirmComp.className = "btn btn-sm btn-success disabled";
            btnConfirmComp.disabled = true;
            btnConfirmComp.innerHTML = `<i class="bi bi-check2-all me-1"></i>Completed`;
        }
        const tripSubmitBtn = document.getElementById("btn-submit-evac-trip");
        if (tripSubmitBtn) {
            tripSubmitBtn.disabled = true;
            tripSubmitBtn.classList.add("disabled");
        }
        return;
    }

    // Active mission: enable stage buttons and remove disabled state
    allStageButtons.forEach(btn => {
        if (btn) {
            btn.disabled = false;
            btn.classList.remove("disabled");
        }
    });
    const tripSubmitBtn = document.getElementById("btn-submit-evac-trip");
    if (tripSubmitBtn) {
        tripSubmitBtn.disabled = false;
        tripSubmitBtn.classList.remove("disabled");
    }

    // Reset styles
    [btnDispatch, btnArrived, btnStartEvac, btnArrivedShelter].forEach(btn => {
        if (btn) btn.className = "btn btn-sm btn-outline-primary";
    });
    if (btnConfirmComp) {
        btnConfirmComp.className = "btn btn-sm btn-success fw-bold";
        btnConfirmComp.innerHTML = `<i class="bi bi-check2-all me-1"></i>5. Confirm Completion`;
    }

    if (currentStage === "DISPATCHED" && btnDispatch) {
        btnDispatch.className = "btn btn-sm btn-primary active";
    } else if (currentStage === "ARRIVED_AT_SCENE" && btnArrived) {
        btnArrived.className = "btn btn-sm btn-primary active";
    } else if (currentStage === "EVACUATION_STARTED" && btnStartEvac) {
        btnStartEvac.className = "btn btn-sm btn-primary active";
    } else if (currentStage === "ARRIVED_AT_SHELTER" && btnArrivedShelter) {
        btnArrivedShelter.className = "btn btn-sm btn-primary active";
    }
}

/**
 * Advances a mission milestone stage (dispatch, arrived, start evacuation, arrived at shelter, complete)
 */
async function advanceMissionStage(missionId, action) {
    if (!missionId) return;

    // Inactive guard: prevent dispatching requests on completed terminal missions
    const btnConfirmComp = document.getElementById("btn-stage-confirm-completion");
    if (btnConfirmComp && btnConfirmComp.disabled && action !== "confirm_completion") {
        return;
    }
    try {
        const res = await fetch(`/api/rescue-operations/missions/${encodeURIComponent(missionId)}/stage?action=${encodeURIComponent(action)}&actor=TACTICAL_DISPATCHER`, {
            method: "POST"
        });
        if (!res.ok) {
            const errJson = await res.json().catch(() => ({}));
            throw new Error(errJson.error || `HTTP ${res.status}`);
        }
        const updated = await res.json();
        renderActiveMission(updated);

        // Refresh request queue to reflect status changes (e.g. IN_PROGRESS upon arrival)
        await loadRescueOperationsView();

    } catch (err) {
        alert("Failed to advance mission stage: " + err.message);
    }
}

/**
 * Handles recording an evacuation delivery trip
 * Enforces partial delivery accounting (24 of 28 people delivered leaves request IN_PROGRESS)
 * Resets trip form to blank after submission (Requirement 3)
 */
async function handleRecordEvacuationTrip(e) {
    e.preventDefault();
    if (!currentRescueMissionId) {
        alert("No active mission selected");
        return;
    }

    const tripNumber = parseInt(document.getElementById("trip-input-number")?.value || "1", 10);
    const peoplePickedUp = parseInt(document.getElementById("trip-input-picked")?.value || "0", 10);
    const peopleDelivered = parseInt(document.getElementById("trip-input-delivered")?.value || "0", 10);
    const peopleRemaining = parseInt(document.getElementById("trip-input-remaining")?.value || "0", 10);
    const shelterId = document.getElementById("trip-input-shelter")?.value || "SHELTER-1";
    const notes = document.getElementById("trip-input-notes")?.value || "";

    const payload = {
        tripNumber: tripNumber,
        peoplePickedUp: peoplePickedUp,
        peopleDelivered: peopleDelivered,
        peopleRemaining: peopleRemaining,
        peopleUnaccountedFor: 0,
        destinationShelterId: shelterId,
        notes: notes
    };

    try {
        const res = await fetch(`/api/rescue-operations/missions/${encodeURIComponent(currentRescueMissionId)}/trips`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const errJson = await res.json().catch(() => ({}));
            throw new Error(errJson.error || `HTTP ${res.status}`);
        }

        currentMissionRemaining = peopleRemaining;

        // Reset the trip form to blank after each submission (Requirement 3)
        const evacForm = document.getElementById("form-record-evac-trip");
        if (evacForm) evacForm.reset();
        const tripNumInput = document.getElementById("trip-input-number");
        if (tripNumInput) tripNumInput.value = "";
        const pickedInput = document.getElementById("trip-input-picked");
        if (pickedInput) pickedInput.value = "";
        const delivInput = document.getElementById("trip-input-delivered");
        if (delivInput) delivInput.value = "";
        const remInput = document.getElementById("trip-input-remaining");
        if (remInput) remInput.value = "";
        const notesInput = document.getElementById("trip-input-notes");
        if (notesInput) notesInput.value = "";

        // Fetch refreshed mission
        const mRes = await fetch(`/api/rescue-operations/missions/${encodeURIComponent(currentRescueMissionId)}`);
        if (mRes.ok) {
            const mData = await mRes.json();
            renderActiveMission(mData);
        }

        // Refresh tactical table
        await loadRescueOperationsView();

        if (peopleRemaining > 0) {
            alert(`Trip #${tripNumber} recorded: ${peopleDelivered} people safely delivered to shelter. Because ${peopleRemaining} individuals remain in the flood zone, the emergency request remains IN_PROGRESS.`);
        } else {
            alert(`Trip #${tripNumber} recorded: All evacuees delivered to safety.`);
        }

    } catch (err) {
        alert("Failed to record evacuation trip: " + err.message);
    }
}

/**
 * Loads demonstration fleets, crews, and shelters ([DEMO DATA])
 */
async function loadDemoResources() {
    try {
        const res = await fetch("/api/rescue-operations/resources");
        if (!res.ok) return;
        const data = await res.json();

        // Cache shelter names
        if (Array.isArray(data.shelters)) {
            data.shelters.forEach(s => {
                if (s.shelterId && s.name) {
                    shelterNameMap[s.shelterId] = s.name;
                }
            });
        }

        // Render Boats
        const boatsList = document.getElementById("rescue-demo-boats-list");
        if (boatsList) {
            boatsList.innerHTML = (data.boats || []).map(b => `
                <div class="border-bottom py-1">
                    <div class="fw-bold text-dark">${escapeHtml(b.name)}</div>
                    <div class="text-muted tiny">Cap: ${b.passengerCapacity} | Speed: ${b.maxWaterSpeedKmh} km/h | Swift-Water: ${b.swiftWaterCapable ? 'YES' : 'NO'}</div>
                </div>
            `).join("") || '<div class="text-muted tiny">No boats</div>';
        }

        // Render Teams
        const teamsList = document.getElementById("rescue-demo-teams-list");
        if (teamsList) {
            teamsList.innerHTML = (data.teams || []).map(t => `
                <div class="border-bottom py-1">
                    <div class="fw-bold text-dark">${escapeHtml(t.name)}</div>
                    <div class="text-muted tiny">${t.memberCount} Members | ${(t.certifications || []).join(", ")}</div>
                </div>
            `).join("") || '<div class="text-muted tiny">No teams</div>';
        }

        // Render Shelters & populate select dropdown
        const sheltersList = document.getElementById("rescue-demo-shelters-list");
        const shelterSelect = document.getElementById("trip-input-shelter");
        if (sheltersList) {
            sheltersList.innerHTML = (data.shelters || []).map(s => `
                <div class="border-bottom py-1">
                    <div class="fw-bold text-dark">${escapeHtml(s.name)}</div>
                    <div class="text-muted tiny">Cap: ${s.remainingCapacity}/${s.totalCapacity} | Medical: ${s.medicalSupportAvailable ? 'YES' : 'NO'} | Open: ${s.open ? 'YES' : 'NO'}</div>
                </div>
            `).join("") || '<div class="text-muted tiny">No shelters</div>';
        }

        if (shelterSelect && Array.isArray(data.shelters)) {
            const openShelters = data.shelters.filter(s => s.open && s.remainingCapacity > 0);
            if (openShelters.length === 0) {
                shelterSelect.innerHTML = `<option value="" disabled selected>No open shelters available (all closed/full)</option>`;
            } else {
                shelterSelect.innerHTML = openShelters
                    .map(s => `<option value="${escapeHtml(s.shelterId)}">${escapeHtml(s.name)} (Capacity remaining: ${s.remainingCapacity})</option>`)
                    .join("");
            }
        }

    } catch (err) {
        console.error("Failed to load demo resources:", err);
    }
}

/* ==============================================================================
   PERSON 3: Relief Supplies & Multi-Zone Delivery Logistics Center (Phase 8)
   ============================================================================== */

let selectedEligibleRequestIds = new Set();
let currentInspectingPlanId = null;
let currentCommandMissionId = null;
let activeDepotsCache = [];
let eligibleRequestsCache = [];
let availableVehiclesCache = [];
let currentInspectingDepotId = null;

/**
 * Initializes and binds all Supplies & Logistics UI event listeners
 */
function initSuppliesLogistics() {
    // 1. Global Refresh Button
    const refreshBtn = document.getElementById("btn-refresh-supplies-all");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", () => {
            loadSuppliesLogisticsView();
        });
    }

    // 2. Subtab click listeners to ensure responsive lazy-loading
    const subtabs = document.querySelectorAll("#supplies-subtabs button[data-bs-toggle='pill']");
    subtabs.forEach(tab => {
        tab.addEventListener("shown.bs.tab", (e) => {
            const target = e.target.getAttribute("data-bs-target");
            if (target === "#supplies-pane-inventory") loadDepotsAndStock();
            else if (target === "#supplies-pane-requests") loadEligibleDemands();
            else if (target === "#supplies-pane-plans") loadDeliveryPlans();
            else if (target === "#supplies-pane-fleet") loadFleetVehicles();
            else if (target === "#supplies-pane-missions") loadActiveMissions();
            else if (target === "#supplies-pane-audit") loadDeliveryAuditLog();
        });
    });

    // 3. Inventory: Create Depot & Add Stock Modals
    const btnOpenCreateDepot = document.getElementById("btn-open-create-depot");
    if (btnOpenCreateDepot) {
        btnOpenCreateDepot.addEventListener("click", () => {
            openCreateDepotModal();
        });
    }

    const formCreateDepot = document.getElementById("form-create-depot");
    if (formCreateDepot) {
        formCreateDepot.addEventListener("submit", submitCreateDepot);
    }

    const btnDepotDetailRestock = document.getElementById("btn-depot-detail-restock");
    if (btnDepotDetailRestock) {
        btnDepotDetailRestock.addEventListener("click", () => {
            const modalDetail = bootstrap.Modal.getInstance(document.getElementById("modal-depot-detail"));
            if (modalDetail) modalDetail.hide();
            if (currentInspectingDepotId) {
                openAddStockModal(currentInspectingDepotId);
            }
        });
    }

    const btnOpenAddStock = document.getElementById("btn-open-add-stock");
    if (btnOpenAddStock) {
        btnOpenAddStock.addEventListener("click", () => {
            openAddStockModal();
        });
    }

    const formAddStock = document.getElementById("form-add-stock");
    if (formAddStock) {
        formAddStock.addEventListener("submit", submitAddStock);
    }

    const stockTypeSelect = document.getElementById("stock-input-type");
    if (stockTypeSelect) {
        stockTypeSelect.addEventListener("change", (e) => {
            const unitInput = document.getElementById("stock-input-unit");
            if (!unitInput) return;
            if (e.target.value === "FOOD_RATIONS") unitInput.value = "packets";
            else if (e.target.value === "POTABLE_WATER") unitInput.value = "litres";
            else if (e.target.value === "MEDICAL_KIT") unitInput.value = "kits";
            else unitInput.value = "units";
        });
    }

    // 4. Eligible Demands: Filter change listeners & Checkbox selection
    const filterZone = document.getElementById("filter-eligible-zone");
    const filterType = document.getElementById("filter-eligible-type");
    const filterSev = document.getElementById("filter-eligible-severity");
    [filterZone, filterType, filterSev].forEach(el => {
        if (el) el.addEventListener("change", () => loadEligibleDemands());
    });

    const checkAll = document.getElementById("check-all-eligible");
    if (checkAll) {
        checkAll.addEventListener("change", (e) => {
            const checkboxes = document.querySelectorAll(".eligible-req-checkbox");
            checkboxes.forEach(cb => {
                cb.checked = e.target.checked;
                const id = Number(cb.getAttribute("data-id"));
                if (e.target.checked) selectedEligibleRequestIds.add(id);
                else selectedEligibleRequestIds.delete(id);
            });
            updateEligibleSelectionUI();
        });
    }

    const btnOpenCreatePlan = document.getElementById("btn-open-create-plan");
    if (btnOpenCreatePlan) {
        btnOpenCreatePlan.addEventListener("click", () => openCreatePlanModal());
    }

    const formCreatePlan = document.getElementById("form-create-plan");
    if (formCreatePlan) {
        formCreatePlan.addEventListener("submit", submitCreatePlan);
    }

    // 5. Plans Workspace Buttons
    const btnClosePlan = document.getElementById("btn-close-plan-workspace");
    if (btnClosePlan) {
        btnClosePlan.addEventListener("click", () => {
            const ws = document.getElementById("plan-inspection-workspace");
            if (ws) ws.classList.add("d-none");
            currentInspectingPlanId = null;
        });
    }

    const btnPlanValidate = document.getElementById("btn-plan-validate");
    if (btnPlanValidate) {
        btnPlanValidate.addEventListener("click", () => planActionValidate());
    }

    const btnPlanApprove = document.getElementById("btn-plan-approve");
    if (btnPlanApprove) {
        btnPlanApprove.addEventListener("click", () => openPlanConfirmModal("APPROVE"));
    }

    const btnPlanReject = document.getElementById("btn-plan-reject");
    if (btnPlanReject) {
        btnPlanReject.addEventListener("click", () => openRejectAndCreatePlanPanel(currentInspectingPlanId));
    }

    const btnCloseManualPlan = document.getElementById("btn-close-manual-plan");
    if (btnCloseManualPlan) {
        btnCloseManualPlan.addEventListener("click", () => {
            const mp = document.getElementById("manual-plan-panel");
            if (mp) mp.classList.add("d-none");
        });
    }

    const btnPlanExpire = document.getElementById("btn-plan-expire");
    if (btnPlanExpire) {
        btnPlanExpire.addEventListener("click", () => openPlanConfirmModal("EXPIRE"));
    }

    const formPlanConfirm = document.getElementById("form-plan-confirm");
    if (formPlanConfirm) {
        formPlanConfirm.addEventListener("submit", submitPlanConfirm);
    }

    const btnCheckSuitability = document.getElementById("btn-check-suitability");
    if (btnCheckSuitability) {
        btnCheckSuitability.addEventListener("click", () => checkCargoSuitability());
    }

    const btnAssignVehicle = document.getElementById("btn-assign-vehicle");
    if (btnAssignVehicle) {
        btnAssignVehicle.addEventListener("click", () => assignVehicleToPlan());
    }

    const btnReleaseVehicle = document.getElementById("btn-release-vehicle");
    if (btnReleaseVehicle) {
        btnReleaseVehicle.addEventListener("click", () => releaseVehicleFromPlan());
    }

    const btnPlanDispatch = document.getElementById("btn-plan-dispatch");
    if (btnPlanDispatch) {
        btnPlanDispatch.addEventListener("click", () => dispatchPlanMission());
    }

    // 6. Fleet: Register Vehicle Modal
    const btnOpenRegVeh = document.getElementById("btn-open-register-vehicle");
    if (btnOpenRegVeh) {
        btnOpenRegVeh.addEventListener("click", () => {
            const form = document.getElementById("form-register-vehicle");
            if (form) form.reset();
            const err = document.getElementById("veh-error-feedback");
            if (err) err.classList.add("d-none");
            const truckFields = document.getElementById("veh-truck-fields");
            const boatFields = document.getElementById("veh-boat-fields");
            if (truckFields) truckFields.classList.remove("d-none");
            if (boatFields) boatFields.classList.add("d-none");
            const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-register-vehicle"));
            modal.show();
        });
    }

    const vehTypeSelect = document.getElementById("veh-input-type");
    if (vehTypeSelect) {
        vehTypeSelect.addEventListener("change", (e) => {
            const isBoat = e.target.value === "BOAT";
            const truckFields = document.getElementById("veh-truck-fields");
            const boatFields = document.getElementById("veh-boat-fields");
            if (truckFields) truckFields.classList.toggle("d-none", isBoat);
            if (boatFields) boatFields.classList.toggle("d-none", !isBoat);
        });
    }

    const formRegisterVeh = document.getElementById("form-register-vehicle");
    if (formRegisterVeh) {
        formRegisterVeh.addEventListener("submit", submitRegisterVehicle);
    }

    // 7. Missions: Filter & Workspace Actions
    const filterMissionStatus = document.getElementById("filter-mission-status");
    if (filterMissionStatus) {
        filterMissionStatus.addEventListener("change", () => loadActiveMissions());
    }

    const btnCloseMission = document.getElementById("btn-close-mission-workspace");
    if (btnCloseMission) {
        btnCloseMission.addEventListener("click", () => {
            const ws = document.getElementById("mission-command-workspace");
            if (ws) ws.classList.add("d-none");
            const subtitle = document.getElementById("delivery-mission-workspace-subtitle") || ws?.querySelector("#mission-workspace-subtitle");
            if (subtitle) subtitle.textContent = "Commanding Mission #--";
            currentCommandMissionId = null;
        });
    }

    const btnMissionStart = document.getElementById("btn-mission-start");
    if (btnMissionStart) {
        btnMissionStart.addEventListener("click", () => missionStart());
    }

    const btnMissionComplete = document.getElementById("btn-mission-complete");
    if (btnMissionComplete) {
        btnMissionComplete.addEventListener("click", () => missionComplete());
    }

    const btnMissionCancel = document.getElementById("btn-mission-cancel");
    if (btnMissionCancel) {
        btnMissionCancel.addEventListener("click", () => openCancelMissionModal());
    }

    const formCancelMission = document.getElementById("form-cancel-mission");
    if (formCancelMission) {
        formCancelMission.addEventListener("submit", submitCancelMission);
    }

    // 8. Delivery Recording & Stop Action Forms
    const formRecordDelivery = document.getElementById("form-record-delivery");
    if (formRecordDelivery) {
        formRecordDelivery.addEventListener("submit", submitRecordDelivery);
    }

    const reqSelect = document.getElementById("rec-delivery-request-select");
    if (reqSelect) {
        reqSelect.addEventListener("change", (e) => {
            const opt = e.target.selectedOptions[0];
            const plannedQtyInput = document.getElementById("rec-delivery-planned-qty");
            const actualQtyInput = document.getElementById("rec-delivery-actual-qty");
            if (opt && opt.dataset.planned) {
                plannedQtyInput.value = `${opt.dataset.planned} ${opt.dataset.unit || ''}`;
                actualQtyInput.max = opt.dataset.planned;
                actualQtyInput.value = opt.dataset.planned;
            } else {
                plannedQtyInput.value = "";
                actualQtyInput.value = "";
            }
        });
    }

    const formStopAction = document.getElementById("form-stop-action");
    if (formStopAction) {
        formStopAction.addEventListener("submit", submitStopFailed);
    }

    const btnRefreshAudit = document.getElementById("btn-refresh-audit");
    if (btnRefreshAudit) {
        btnRefreshAudit.addEventListener("click", () => loadDeliveryAuditLog());
    }
}

/**
 * Main Loader function for Supplies & Logistics Center
 */
async function loadSuppliesLogisticsView() {
    populateEligibleZoneFilter();
    await Promise.allSettled([
        loadDepotsAndStock(),
        loadEligibleDemands(),
        loadDeliveryPlans(),
        loadFleetVehicles(),
        loadActiveMissions(),
        loadDeliveryAuditLog()
    ]);
}

/**
 * 1. DEPOTS & INVENTORY MANAGEMENT
 */
async function loadDepotsAndStock() {
    const tbody = document.getElementById("depots-tbody");
    if (!tbody) return;

    try {
        const res = await fetch("/api/supply-operations/depots");
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const depots = await res.json();
        activeDepotsCache = Array.isArray(depots) ? depots : [];

        let foodAvail = 0, foodRes = 0, foodTot = 0;
        let waterAvail = 0, waterRes = 0, waterTot = 0;
        let medAvail = 0, medRes = 0, medTot = 0;

        tbody.innerHTML = "";
        if (activeDepotsCache.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" class="text-center py-3 text-muted">No active relief depots registered in the system.</td></tr>`;
        } else {
            activeDepotsCache.forEach(depot => {
                let dFoodA = 0, dFoodR = 0, dFoodT = 0;
                let dWaterA = 0, dWaterR = 0, dWaterT = 0;
                let dMedA = 0, dMedR = 0, dMedT = 0;

                (depot.inventories || []).forEach(inv => {
                    const avail = Number(inv.availableQuantity) || 0;
                    const res = Number(inv.reservedQuantity) || 0;
                    const tot = Number(inv.totalQuantity) || (avail + res);

                    if (inv.supplyItemType === "FOOD_RATIONS") {
                        dFoodA += avail; dFoodR += res; dFoodT += tot;
                        foodAvail += avail; foodRes += res; foodTot += tot;
                    } else if (inv.supplyItemType === "POTABLE_WATER") {
                        dWaterA += avail; dWaterR += res; dWaterT += tot;
                        waterAvail += avail; waterRes += res; waterTot += tot;
                    } else if (inv.supplyItemType === "MEDICAL_KIT") {
                        dMedA += avail; dMedR += res; dMedT += tot;
                        medAvail += avail; medRes += res; medTot += tot;
                    }
                });

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${escapeHtml(depot.depotId)}</td>
                    <td class="fw-semibold text-dark">${escapeHtml(depot.depotName)}</td>
                    <td>${escapeHtml(depot.zoneName || (depot.zoneId ? 'Zone #' + depot.zoneId : 'Unassigned'))}</td>
                    <td class="small text-muted">${escapeHtml(depot.address || '-')}</td>
                    <td><span class="text-success fw-bold">${dFoodA.toFixed(0)}</span> / <span class="text-danger">${dFoodR.toFixed(0)}</span> / <strong class="text-dark">${dFoodT.toFixed(0)}</strong> <span class="text-muted tiny">pkts</span></td>
                    <td><span class="text-success fw-bold">${dWaterA.toFixed(0)}</span> / <span class="text-danger">${dWaterR.toFixed(0)}</span> / <strong class="text-dark">${dWaterT.toFixed(0)}</strong> <span class="text-muted tiny">L</span></td>
                    <td><span class="text-success fw-bold">${dMedA.toFixed(0)}</span> / <span class="text-danger">${dMedR.toFixed(0)}</span> / <strong class="text-dark">${dMedT.toFixed(0)}</strong> <span class="text-muted tiny">kits</span></td>
                    <td class="badge-col">${depot.active ? '<span class="badge bg-success">ACTIVE</span>' : '<span class="badge bg-secondary">INACTIVE</span>'}</td>
                    <td class="text-center text-nowrap">
                        <button type="button" class="btn btn-sm btn-outline-primary btn-view-depot me-1" data-id="${escapeHtml(depot.depotId)}" title="View details and inventory breakdown">
                            <i class="bi bi-eye me-1"></i>Details
                        </button>
                        <button type="button" class="btn btn-sm btn-outline-success btn-restock-depot" data-id="${escapeHtml(depot.depotId)}" title="Restock this warehouse">
                            <i class="bi bi-plus-lg me-1"></i>Stock
                        </button>
                    </td>
                `;
                tbody.appendChild(tr);
            });
        }

        // Update Global Stock KPI summary cards
        const kpiFA = document.getElementById("kpi-food-available");
        const kpiFR = document.getElementById("kpi-food-reserved");
        const kpiFT = document.getElementById("kpi-food-total");
        if (kpiFA) kpiFA.innerHTML = `${foodAvail.toFixed(0)} <span class="fs-6 fw-normal text-muted">avail</span>`;
        if (kpiFR) kpiFR.textContent = foodRes.toFixed(0);
        if (kpiFT) kpiFT.textContent = foodTot.toFixed(0);

        const kpiWA = document.getElementById("kpi-water-available");
        const kpiWR = document.getElementById("kpi-water-reserved");
        const kpiWT = document.getElementById("kpi-water-total");
        if (kpiWA) kpiWA.innerHTML = `${waterAvail.toFixed(0)} <span class="fs-6 fw-normal text-muted">avail</span>`;
        if (kpiWR) kpiWR.textContent = waterRes.toFixed(0);
        if (kpiWT) kpiWT.textContent = waterTot.toFixed(0);

        const kpiMA = document.getElementById("kpi-medical-available");
        const kpiMR = document.getElementById("kpi-medical-reserved");
        const kpiMT = document.getElementById("kpi-medical-total");
        if (kpiMA) kpiMA.innerHTML = `${medAvail.toFixed(0)} <span class="fs-6 fw-normal text-muted">avail</span>`;
        if (kpiMR) kpiMR.textContent = medRes.toFixed(0);
        if (kpiMT) kpiMT.textContent = medTot.toFixed(0);

        // Attach Details and Restock buttons
        tbody.querySelectorAll(".btn-view-depot").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const depotId = Number(e.currentTarget.getAttribute("data-id"));
                viewDepotDetails(depotId);
            });
        });

        tbody.querySelectorAll(".btn-restock-depot").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const depotId = Number(e.currentTarget.getAttribute("data-id"));
                openAddStockModal(depotId);
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Failed to query depots: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function openAddStockModal(preselectedDepotId) {
    const depotSelect = document.getElementById("stock-input-depot");
    if (depotSelect) {
        depotSelect.innerHTML = `<option value="">-- Select Active Depot --</option>`;
        activeDepotsCache.forEach(d => {
            const opt = document.createElement("option");
            opt.value = d.depotId;
            opt.textContent = `${d.depotName} (ID #${d.depotId}${d.zoneName ? ' - ' + d.zoneName : ''})`;
            if (preselectedDepotId && d.depotId === preselectedDepotId) {
                opt.selected = true;
            }
            depotSelect.appendChild(opt);
        });
    }

    const form = document.getElementById("form-add-stock");
    if (form) {
        document.getElementById("stock-input-quantity").value = "";
        document.getElementById("stock-input-confirm").checked = false;
        const err = document.getElementById("stock-error-feedback");
        if (err) err.classList.add("d-none");
    }

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-add-stock"));
    modal.show();
}

async function submitAddStock(e) {
    e.preventDefault();
    const depotId = document.getElementById("stock-input-depot").value;
    const supplyItemType = document.getElementById("stock-input-type").value;
    const quantity = parseFloat(document.getElementById("stock-input-quantity").value);
    const unit = document.getElementById("stock-input-unit").value;
    const btnSubmit = document.getElementById("btn-submit-add-stock");
    const errBox = document.getElementById("stock-error-feedback");

    if (!depotId) {
        if (errBox) { errBox.textContent = "Please select a target depot."; errBox.classList.remove("d-none"); }
        return;
    }
    if (isNaN(quantity) || quantity <= 0) {
        if (errBox) { errBox.textContent = "Quantity must be a positive number."; errBox.classList.remove("d-none"); }
        return;
    }

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span>Saving...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch(`/api/supply-operations/depots/${depotId}/stock`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ supplyItemType, quantity, unit })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-add-stock"));
        modal.hide();

        showSuppliesAlert(`Successfully added ${quantity} ${unit} of ${supplyItemType} to Depot #${depotId}!`);
        await loadDepotsAndStock();
        await loadEligibleDemands();
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Restock failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-save me-1"></i>Commit Restock`;
    }
}

/**
 * Populates the monitored zone select dropdown inside Create Depot modal
 */
async function populateDepotZoneSelect() {
    const sel = document.getElementById("create-depot-input-zone");
    if (!sel) return;
    sel.innerHTML = `<option value="">-- Select Monitored Flood Zone --</option>`;

    try {
        const res = await fetch("/api/zones");
        if (!res.ok) return;
        const zones = await res.json();
        (Array.isArray(zones) ? zones : []).forEach(z => {
            const opt = document.createElement("option");
            opt.value = z.zoneId;
            opt.textContent = `${z.zoneName} (Zone #${z.zoneId}${z.riskLevel ? ' - ' + z.riskLevel : ''})`;
            sel.appendChild(opt);
        });
    } catch (e) {
        console.warn("Could not load zones for depot creation:", e);
    }
}

/**
 * Opens Create Relief Supply Depot modal
 */
async function openCreateDepotModal() {
    const form = document.getElementById("form-create-depot");
    if (form) form.reset();
    const activeInput = document.getElementById("create-depot-input-active");
    if (activeInput) activeInput.checked = true;
    const err = document.getElementById("create-depot-error-feedback");
    if (err) err.classList.add("d-none");

    await populateDepotZoneSelect();

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-create-depot"));
    modal.show();
}

/**
 * Handles Create Relief Supply Depot submission to POST /api/supply-operations/depots
 */
async function submitCreateDepot(e) {
    e.preventDefault();
    const nameInput = document.getElementById("create-depot-input-name");
    const zoneInput = document.getElementById("create-depot-input-zone");
    const addrInput = document.getElementById("create-depot-input-address");
    const activeInput = document.getElementById("create-depot-input-active");
    const btnSubmit = document.getElementById("btn-submit-create-depot");
    const errBox = document.getElementById("create-depot-error-feedback");

    const depotName = nameInput ? nameInput.value.trim() : "";
    const zoneId = zoneInput ? Number(zoneInput.value) : null;
    const address = addrInput ? addrInput.value.trim() : "";
    const active = activeInput ? activeInput.checked : true;

    if (!depotName) {
        if (errBox) { errBox.textContent = "Depot Name is required."; errBox.classList.remove("d-none"); }
        return;
    }
    if (!zoneId || isNaN(zoneId)) {
        if (errBox) { errBox.textContent = "Please select a valid monitored flood zone."; errBox.classList.remove("d-none"); }
        return;
    }

    if (btnSubmit) {
        btnSubmit.disabled = true;
        btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span>Registering...`;
    }
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch("/api/supply-operations/depots", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                depotName,
                address: address || null,
                zoneId,
                active
            })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const createdDepot = await res.json();
        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-create-depot"));
        modal.hide();

        showSuppliesAlert(`Successfully registered Relief Depot #${createdDepot.depotId} ("${escapeHtml(createdDepot.depotName)}")!`);
        await loadDepotsAndStock();
        await loadEligibleDemands();
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Registration failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        if (btnSubmit) {
            btnSubmit.disabled = false;
            btnSubmit.innerHTML = `<i class="bi bi-check2-circle me-1"></i>Register Depot`;
        }
    }
}

/**
 * Inspects an individual depot's details and complete inventory breakdown
 */
async function viewDepotDetails(depotId) {
    currentInspectingDepotId = depotId;
    const modalEl = document.getElementById("modal-depot-detail");
    if (!modalEl) return;

    document.getElementById("depot-detail-name").textContent = `Depot #${depotId}`;
    document.getElementById("depot-detail-id").textContent = `#${depotId}`;
    document.getElementById("depot-detail-zone").textContent = "Loading...";
    document.getElementById("depot-detail-address").textContent = "Loading...";
    document.getElementById("depot-detail-status").innerHTML = `<span class="spinner-border spinner-border-sm text-secondary"></span>`;
    const tbody = document.getElementById("depot-detail-inventory-tbody");
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-2 text-muted"><span class="spinner-border spinner-border-sm me-1"></span>Loading inventory balances...</td></tr>`;

    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
    modal.show();

    try {
        const res = await fetch(`/api/supply-operations/depots/${depotId}`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const d = await res.json();

        document.getElementById("depot-detail-name").textContent = d.depotName || `Depot #${depotId}`;
        document.getElementById("depot-detail-id").textContent = `#${d.depotId}`;
        document.getElementById("depot-detail-zone").textContent = d.zoneName ? `${d.zoneName} (Zone #${d.zoneId})` : (d.zoneId ? `Zone #${d.zoneId}` : 'Unassigned');
        document.getElementById("depot-detail-address").textContent = d.address || '-';
        document.getElementById("depot-detail-status").innerHTML = `<span class="badge ${d.active ? 'bg-success' : 'bg-secondary'}">${d.active ? 'ACTIVE' : 'INACTIVE'}</span>`;

        tbody.innerHTML = "";
        const invs = Array.isArray(d.inventories) ? d.inventories : [];
        if (invs.length === 0) {
            tbody.innerHTML = `<tr><td colspan="5" class="text-center py-2 text-muted">No inventory records currently allocated at this depot. Use "Restock This Depot" to add relief supplies.</td></tr>`;
        } else {
            invs.forEach(inv => {
                const avail = Number(inv.availableQuantity) || 0;
                const resv = Number(inv.reservedQuantity) || 0;
                const tot = Number(inv.totalQuantity) || (avail + resv);
                const unit = inv.unit || (inv.supplyItemType === "FOOD_RATIONS" ? "packets" : (inv.supplyItemType === "POTABLE_WATER" ? "litres" : "kits"));

                let typeLabel = inv.supplyItemType;
                if (inv.supplyItemType === "FOOD_RATIONS") typeLabel = "Emergency Food Rations";
                else if (inv.supplyItemType === "POTABLE_WATER") typeLabel = "Potable Drinking Water";
                else if (inv.supplyItemType === "MEDICAL_KIT") typeLabel = "Trauma & Medical Kits";

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-semibold">${escapeHtml(typeLabel)} <span class="badge bg-light text-secondary border font-monospace ms-1">${escapeHtml(inv.supplyItemType)}</span></td>
                    <td class="text-success fw-bold font-monospace">${avail.toFixed(1)}</td>
                    <td class="text-danger font-monospace">${resv.toFixed(1)}</td>
                    <td class="text-dark fw-bold font-monospace">${tot.toFixed(1)}</td>
                    <td class="text-muted small">${escapeHtml(unit)}</td>
                `;
                tbody.appendChild(tr);
            });
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-danger small py-2"><i class="bi bi-wifi-off me-1"></i>Failed to fetch depot details: ${escapeHtml(err.message)}</td></tr>`;
    }
}

/**
 * 2. ELIGIBLE DEMANDS & MULTI-DEPOT SOURCING
 */
async function populateEligibleZoneFilter() {
    const sel = document.getElementById("filter-eligible-zone");
    if (!sel || sel.children.length > 1) return;

    try {
        const res = await fetch("/api/zones");
        if (!res.ok) return;
        const zones = await res.json();
        (Array.isArray(zones) ? zones : []).forEach(z => {
            const opt = document.createElement("option");
            opt.value = z.zoneId;
            opt.textContent = `${z.zoneName} (ID #${z.zoneId})`;
            sel.appendChild(opt);
        });
    } catch (e) {
        // Non-blocking
    }
}

async function loadEligibleDemands() {
    const tbody = document.getElementById("eligible-requests-tbody");
    if (!tbody) return;

    const zoneId = document.getElementById("filter-eligible-zone")?.value;
    const supplyType = document.getElementById("filter-eligible-type")?.value;
    const severity = document.getElementById("filter-eligible-severity")?.value;

    const params = new URLSearchParams();
    if (zoneId) params.append("zoneId", zoneId);
    if (supplyType) params.append("supplyType", supplyType);
    if (severity) params.append("severity", severity);

    tbody.innerHTML = `<tr><td colspan="11" class="text-center py-3 text-muted"><span class="spinner-border spinner-border-sm me-1 text-primary"></span>Filtering eligible supply demands...</td></tr>`;

    try {
        const res = await fetch(`/api/supply-operations/requests/eligible?${params.toString()}`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();
        eligibleRequestsCache = Array.isArray(data) ? data : [];

        tbody.innerHTML = "";
        if (eligibleRequestsCache.length === 0) {
            tbody.innerHTML = `<tr><td colspan="11" class="text-center py-3 text-muted">No eligible supply requests match the selected criteria.</td></tr>`;
            updateEligibleSelectionUI();
            return;
        }

        eligibleRequestsCache.forEach(req => {
            const isChecked = selectedEligibleRequestIds.has(req.requestId);
            const tr = document.createElement("tr");

            let typeBadge = `<span class="badge bg-light text-dark border">${escapeHtml(req.supplyItemType)}</span>`;
            if (req.supplyItemType === "FOOD_RATIONS") {
                typeBadge = `<span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle"><i class="bi bi-box2-fill me-1"></i>FOOD</span>`;
            } else if (req.supplyItemType === "POTABLE_WATER") {
                typeBadge = `<span class="badge bg-primary-subtle text-primary border border-primary-subtle"><i class="bi bi-droplet-fill me-1"></i>WATER</span>`;
            } else if (req.supplyItemType === "MEDICAL_KIT") {
                typeBadge = `<span class="badge bg-danger-subtle text-danger border border-danger-subtle"><i class="bi bi-heart-pulse-fill me-1"></i>MEDICAL</span>`;
            }

            const sevBadge = req.severity
                ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
                : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;

            const stockBadge = req.hasSufficientStock
                ? `<span class="badge bg-success-subtle text-success border border-success-subtle"><i class="bi bi-check-circle me-1"></i>Sufficient (${req.availableDepotStock.toFixed(0)})</span>`
                : `<span class="badge bg-warning-subtle text-danger border border-warning-subtle"><i class="bi bi-exclamation-triangle me-1"></i>Shortage (${req.availableDepotStock.toFixed(0)})</span>`;

            tr.innerHTML = `
                <td class="text-center">
                    <input type="checkbox" class="form-check-input eligible-req-checkbox" data-id="${escapeHtml(req.requestId)}" ${isChecked ? 'checked' : ''}>
                </td>
                <td class="fw-bold font-monospace">#${escapeHtml(req.requestId)}</td>
                <td>${typeBadge}</td>
                <td class="fw-semibold">${escapeHtml(req.zoneName || (req.zoneId ? 'Zone #' + req.zoneId : '-'))}</td>
                <td>${sevBadge}</td>
                <td><span class="badge badge-status-${req.status || 'QUEUED'}">${escapeHtml(req.status || 'QUEUED')}</span></td>
                <td>${req.originalRequiredQuantity.toFixed(0)} <span class="text-muted tiny">${escapeHtml(req.unit)}</span></td>
                <td>${req.deliveredQuantity.toFixed(0)} <span class="text-muted tiny">${escapeHtml(req.unit)}</span></td>
                <td><strong class="text-primary">${req.remainingDemand.toFixed(0)}</strong> <span class="text-muted tiny">${escapeHtml(req.unit)}</span></td>
                <td>${stockBadge}</td>
                <td class="text-center">
                    <button type="button" class="btn btn-sm btn-outline-info btn-preview-sourcing" data-id="${escapeHtml(req.requestId)}">
                        <i class="bi bi-boxes me-1"></i>Preview Sourcing
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        // Bind Checkboxes
        tbody.querySelectorAll(".eligible-req-checkbox").forEach(cb => {
            cb.addEventListener("change", (e) => {
                const id = Number(e.target.getAttribute("data-id"));
                if (e.target.checked) selectedEligibleRequestIds.add(id);
                else selectedEligibleRequestIds.delete(id);
                updateEligibleSelectionUI();
            });
        });

        // Bind Sourcing Preview buttons
        tbody.querySelectorAll(".btn-preview-sourcing").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const id = Number(e.currentTarget.getAttribute("data-id"));
                previewSourcing(id);
            });
        });

        updateEligibleSelectionUI();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="11" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Failed to query eligible demands: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function updateEligibleSelectionUI() {
    const countSpan = document.getElementById("eligible-selected-count");
    const btnCreatePlan = document.getElementById("btn-open-create-plan");
    const count = selectedEligibleRequestIds.size;

    if (countSpan) countSpan.textContent = count;
    if (btnCreatePlan) btnCreatePlan.disabled = count === 0;

    const checkAll = document.getElementById("check-all-eligible");
    if (checkAll && eligibleRequestsCache.length > 0) {
        checkAll.checked = count === eligibleRequestsCache.length;
    }
}

async function previewSourcing(requestId) {
    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-sourcing-preview"));
    const reqIdEl = document.getElementById("sourcing-preview-req-id");
    const itemEl = document.getElementById("sourcing-preview-item-type");
    const demEl = document.getElementById("sourcing-preview-demanded");
    const srcEl = document.getElementById("sourcing-preview-sourced");
    const alertBox = document.getElementById("sourcing-shortage-alert");
    const alertDetails = document.getElementById("sourcing-shortage-details");
    const tbody = document.getElementById("sourcing-preview-tbody");

    reqIdEl.textContent = `#${requestId}`;
    itemEl.textContent = "...";
    demEl.textContent = "...";
    srcEl.textContent = "...";
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-2 text-muted">Calculating sourcing...</td></tr>`;
    if (alertBox) alertBox.classList.add("d-none");

    modal.show();

    try {
        const res = await fetch(`/api/supply-operations/requests/${requestId}/stock-preview`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const preview = await res.json();

        itemEl.textContent = preview.supplyItemType || "-";
        demEl.textContent = `${preview.requestedQuantity || 0} ${preview.unit || ''}`;
        srcEl.textContent = `${preview.totalAllocatedQuantity || 0} ${preview.unit || ''}`;

        if (preview.shortage && preview.shortage.hasShortage) {
            if (alertBox) {
                alertDetails.textContent = `${preview.shortage.shortageQuantity} ${preview.unit || ''} unfulfilled. Reason: ${preview.shortage.reason || 'Insufficient warehouse stock.'}`;
                alertBox.classList.remove("d-none");
            }
        }

        tbody.innerHTML = "";
        const allocations = Array.isArray(preview.allocations) ? preview.allocations : [];
        if (allocations.length === 0) {
            tbody.innerHTML = `<tr><td colspan="5" class="text-center py-2 text-danger">No active depots contain available stock for this item.</td></tr>`;
        } else {
            allocations.forEach(a => {
                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${escapeHtml(a.depotId)}</td>
                    <td class="fw-semibold">${escapeHtml(a.depotName)}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(a.supplyItemType)}</span></td>
                    <td class="fw-bold text-success">${escapeHtml(a.allocatedQuantity)}</td>
                    <td class="text-muted small">${escapeHtml(a.unit)}</td>
                `;
                tbody.appendChild(tr);
            });
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-danger small py-2"><i class="bi bi-wifi-off me-1"></i>Sourcing calculation failed: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function openCreatePlanModal() {
    if (selectedEligibleRequestIds.size === 0) return;

    const summaryBox = document.getElementById("create-plan-selected-summary");
    if (summaryBox) {
        const selectedReqs = eligibleRequestsCache.filter(r => selectedEligibleRequestIds.has(r.requestId));
        summaryBox.innerHTML = `
            <div class="mb-1"><strong>${selectedReqs.length} Requests Selected:</strong></div>
            <div class="d-flex flex-wrap gap-1">
                ${selectedReqs.map(r => `<span class="badge bg-primary font-monospace">#${escapeHtml(r.requestId)} (${escapeHtml(r.supplyItemType)} - ${escapeHtml(r.zoneName || 'Z' + r.zoneId)})</span>`).join('')}
            </div>
        `;
    }

    const depotSel = document.getElementById("plan-input-depot");
    if (depotSel) {
        depotSel.innerHTML = `<option value="">-- Auto-Select Nearest Stocked Depot --</option>`;
        try {
            const res = await fetch("/api/supply-operations/depots");
            if (res.ok) {
                const depots = await res.json();
                if (Array.isArray(depots)) {
                    depots.filter(d => d.active).forEach(d => {
                        const opt = document.createElement("option");
                        opt.value = d.depotId;
                        opt.textContent = `${d.depotName} (${d.zoneName || 'Zone #' + d.zoneId})`;
                        depotSel.appendChild(opt);
                    });
                }
            }
        } catch (e) {
            // Keep default
        }
    }

    const errBox = document.getElementById("create-plan-error-feedback");
    if (errBox) errBox.classList.add("d-none");
    document.getElementById("plan-input-notes").value = "";

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-create-plan"));
    modal.show();
}

async function submitCreatePlan(e) {
    e.preventDefault();
    const btnSubmit = document.getElementById("btn-submit-create-plan");
    const errBox = document.getElementById("create-plan-error-feedback");
    const notes = document.getElementById("plan-input-notes").value;
    const requestIds = Array.from(selectedEligibleRequestIds);
    const depotSel = document.getElementById("plan-input-depot");
    const startDepotId = depotSel && depotSel.value ? Number(depotSel.value) : null;

    if (requestIds.length === 0) return;

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span>Generating...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const payload = { requestIds, notes };
        if (startDepotId) {
            payload.startDepotId = startDepotId;
        }

        const res = await fetch("/api/supply-operations/plans", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const plan = await res.json();
        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-create-plan"));
        modal.hide();

        selectedEligibleRequestIds.clear();
        showSuppliesAlert(`Draft Delivery Plan #${plan.planId} successfully generated with ${plan.totalPlannedStops} stops!`);

        // Switch to Plans subtab and inspect newly created plan
        const plansTabBtn = document.getElementById("supplies-subtab-plans");
        if (plansTabBtn) bootstrap.Tab.getOrCreateInstance(plansTabBtn).show();

        await loadDeliveryPlans();
        await loadEligibleDemands();
        inspectPlan(plan.planId);
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Failed to create plan: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-check2-circle me-1"></i>Create Draft Plan`;
    }
}

/**
 * 3. DELIVERY PLANS, INSPECTION & ROUTE OPTIMIZATION
 */
async function loadDeliveryPlans() {
    const tbody = document.getElementById("delivery-plans-tbody");
    if (!tbody) return;

    try {
        const res = await fetch("/api/supply-operations/plans");
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const plans = await res.json();

        tbody.innerHTML = "";
        const list = Array.isArray(plans) ? plans : [];
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="10" class="text-center py-3 text-muted">No delivery plans created yet. Select eligible demands to generate a plan.</td></tr>`;
            return;
        }

        list.forEach(p => {
            let statusBadge = `<span class="badge bg-secondary font-monospace">${escapeHtml(p.approvalStatus)}</span>`;
            if (p.approvalStatus === "DRAFT") statusBadge = `<span class="badge bg-warning text-dark font-monospace">DRAFT</span>`;
            else if (p.approvalStatus === "APPROVED") statusBadge = `<span class="badge bg-success font-monospace">APPROVED</span>`;
            else if (p.approvalStatus === "REJECTED") statusBadge = `<span class="badge bg-danger font-monospace">REJECTED</span>`;
            else if (p.approvalStatus === "EXPIRED") statusBadge = `<span class="badge bg-secondary font-monospace">EXPIRED</span>`;

            const shortageBadge = p.hasShortage
                ? `<span class="badge bg-warning text-dark">Shortage</span>`
                : `<span class="badge bg-success">Full</span>`;

            const vehicleInfo = p.assignedVehicleRegistration
                ? `<span class="fw-semibold text-dark">${escapeHtml(p.assignedVehicleRegistration)}</span> <span class="text-muted tiny">(${escapeHtml(p.assignedVehicleType)})</span>`
                : `<span class="text-muted fst-italic">None Assigned</span>`;

            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td class="fw-bold font-monospace">#${escapeHtml(p.planId)}</td>
                <td>${statusBadge}</td>
                <td><span class="fw-bold">${p.totalPlannedStops || 0}</span> stops</td>
                <td class="small text-muted">${escapeHtml(p.routeSummary || '-')}</td>
                <td>${(p.estimatedTotalDistanceKm || 0).toFixed(1)} km <span class="badge bg-light text-dark border tiny">[SIMULATED]</span></td>
                <td>${(p.estimatedTravelTimeMinutes || 0).toFixed(0)} min <span class="badge bg-light text-dark border tiny">[SIMULATED]</span></td>
                <td>${vehicleInfo}</td>
                <td>${shortageBadge}</td>
                <td class="small text-muted">${formatTimestamp(p.createdAt)}</td>
                <td class="text-center">
                    <button type="button" class="btn btn-sm btn-outline-primary btn-inspect-plan" data-id="${escapeHtml(p.planId)}">
                        <i class="bi bi-compass me-1"></i>Inspect
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        tbody.querySelectorAll(".btn-inspect-plan").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const id = Number(e.currentTarget.getAttribute("data-id"));
                inspectPlan(id);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="10" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Failed to load delivery plans: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function inspectPlan(planId) {
    currentInspectingPlanId = planId;
    const ws = document.getElementById("plan-inspection-workspace");
    if (!ws) return;

    ws.classList.remove("d-none");
    ws.scrollIntoView({ behavior: "smooth", block: "start" });

    const manualPanel = document.getElementById("manual-plan-panel");
    if (manualPanel) manualPanel.classList.add("d-none");

    document.getElementById("plan-workspace-title").textContent = `Inspecting Delivery Plan #${planId}`;
    const badge = document.getElementById("plan-workspace-status-badge");
    const stopsTbody = document.getElementById("plan-stops-tbody");
    const depotsTbody = document.getElementById("plan-depots-tbody");
    const routeTbody = document.getElementById("plan-route-legs-tbody");
    const vehInfo = document.getElementById("plan-assigned-vehicle-info");
    const suitDisplay = document.getElementById("cargo-suitability-display");
    if (suitDisplay) suitDisplay.classList.add("d-none");

    stopsTbody.innerHTML = `<tr><td colspan="4" class="text-center py-2 text-muted">Loading stops...</td></tr>`;
    depotsTbody.innerHTML = `<tr><td colspan="4" class="text-center py-2 text-muted">Loading allocations...</td></tr>`;
    routeTbody.innerHTML = `<tr><td colspan="7" class="text-center py-2 text-muted">Calculating simulated route...</td></tr>`;

    try {
        const res = await fetch(`/api/supply-operations/plans/${planId}`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const plan = await res.json();

        // Render Candidate Strategy & Sourcing Evaluations
        const candidateCard = document.getElementById("plan-candidate-evaluations-card");
        const candidateTbody = document.getElementById("plan-candidate-evaluations-tbody");
        const reasonText = document.getElementById("plan-selection-reason-text");
        const stratBadge = document.getElementById("plan-selected-strategy-badge");
        if (candidateCard && candidateTbody) {
            const evals = Array.isArray(plan.candidateEvaluations) ? plan.candidateEvaluations : [];
            if (evals.length > 0 || plan.selectionReason) {
                candidateCard.classList.remove("d-none");
                if (reasonText) reasonText.textContent = plan.selectionReason || "Optimized multi-candidate route.";
                if (stratBadge) {
                    const selCand = evals.find(c => c.selected);
                    stratBadge.textContent = selCand ? (selCand.strategy || "Candidate Strategy") : "Candidate Routing";
                }
                candidateTbody.innerHTML = "";
                evals.forEach(c => {
                    const isSelected = !!c.selected;
                    const tr = document.createElement("tr");
                    if (isSelected) tr.className = "table-success";
                    tr.innerHTML = `
                        <td class="fw-semibold">
                            ${escapeHtml(c.candidateName || c.strategy)}
                            ${isSelected ? '<span class="badge bg-success ms-1"><i class="bi bi-check-circle me-1"></i>SELECTED</span>' : ''}
                        </td>
                        <td>
                            ${c.feasible
                                ? '<span class="badge bg-success">Feasible</span>'
                                : '<span class="badge bg-danger">Rejected</span>'}
                        </td>
                        <td>${c.totalDistanceKm != null ? c.totalDistanceKm.toFixed(1) + ' km' : '-'}</td>
                        <td>${c.totalTravelTimeMinutes != null ? c.totalTravelTimeMinutes.toFixed(0) + ' min' : '-'}</td>
                        <td>${c.vehiclesNeeded != null ? c.vehiclesNeeded : '-'}</td>
                        <td>${c.stopsCount != null ? c.stopsCount : '-'}</td>
                        <td class="small">
                            ${isSelected
                                ? '<span class="text-success fw-bold">' + escapeHtml(c.evaluationDetails || plan.selectionReason || 'Selected optimal candidate') + '</span>'
                                : (c.feasible
                                    ? '<span class="text-muted">' + escapeHtml(c.evaluationDetails || 'Higher distance/time') + '</span>'
                                    : '<span class="text-danger fw-semibold"><i class="bi bi-x-circle me-1"></i>' + escapeHtml(c.rejectionReason || c.evaluationDetails || 'Infeasible') + '</span>')}
                        </td>
                    `;
                    candidateTbody.appendChild(tr);
                });
            } else {
                candidateCard.classList.add("d-none");
            }
        }

        badge.textContent = plan.approvalStatus || "DRAFT";
        badge.className = `badge fs-6 font-monospace ${
            plan.approvalStatus === 'APPROVED' ? 'bg-success' :
            plan.approvalStatus === 'REJECTED' ? 'bg-danger' :
            plan.approvalStatus === 'EXPIRED' ? 'bg-secondary' : 'bg-warning text-dark'
        }`;

        // Configure Action Buttons
        const isDraft = plan.approvalStatus === "DRAFT";
        const isApproved = plan.approvalStatus === "APPROVED";
        const hasVehicle = !!plan.assignedVehicleId;

        document.getElementById("btn-plan-validate").disabled = !isDraft;
        document.getElementById("btn-plan-approve").disabled = !isDraft;
        document.getElementById("btn-plan-reject").disabled = !isDraft;
        document.getElementById("btn-plan-expire").disabled = !(isDraft || isApproved);
        document.getElementById("btn-plan-dispatch").disabled = !(isApproved && hasVehicle);

        // Vehicle Controls
        document.getElementById("btn-assign-vehicle").disabled = !isApproved || hasVehicle;
        document.getElementById("btn-release-vehicle").disabled = !isApproved || !hasVehicle;
        document.getElementById("select-plan-vehicle").disabled = !isApproved || hasVehicle;

        if (hasVehicle) {
            vehInfo.textContent = `Assigned: ${plan.assignedVehicleRegistration} (${plan.assignedVehicleType})`;
            vehInfo.className = "badge bg-success font-monospace";
        } else {
            vehInfo.textContent = isApproved ? "Awaiting Vehicle Assignment" : "Vehicle assignable after approval";
            vehInfo.className = isApproved ? "badge bg-warning text-dark font-monospace" : "badge bg-secondary font-monospace";
        }

        // Render Planned Stops
        stopsTbody.innerHTML = "";
        const stops = Array.isArray(plan.stops) ? plan.stops : [];
        if (stops.length === 0) {
            stopsTbody.innerHTML = `<tr><td colspan="4" class="text-center py-2 text-muted">No stops planned.</td></tr>`;
        } else {
            stops.forEach(s => {
                const allocSummary = (s.allocations || []).map(a =>
                    `Req #${a.requestId}: <strong>${a.allocatedQuantity}</strong> ${a.unit} ${a.supplyItemType}${a.hasShortage ? ' <span class="text-danger">(' + a.shortageQuantity + ' shortage)</span>' : ''}`
                ).join('<br>');

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="text-center fw-bold">${s.stopSequence}</td>
                    <td class="fw-semibold">${escapeHtml(s.zoneName || 'Zone #' + s.zoneId)}</td>
                    <td class="small">${allocSummary || '-'}</td>
                    <td><span class="badge ${s.status === 'DELIVERED' ? 'bg-success' : s.status === 'FAILED' ? 'bg-danger' : 'bg-primary'}">${escapeHtml(s.status || 'PLANNED')}</span></td>
                `;
                stopsTbody.appendChild(tr);
            });
        }

        // Render Depot Contributions
        depotsTbody.innerHTML = "";
        const depots = Array.isArray(plan.depotAllocations) ? plan.depotAllocations : [];
        if (depots.length === 0) {
            depotsTbody.innerHTML = `<tr><td colspan="4" class="text-center py-2 text-muted">No depot allocations.</td></tr>`;
        } else {
            depots.forEach(d => {
                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-semibold">${escapeHtml(d.depotName || 'Depot #' + d.depotId)}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(d.supplyItemType)}</span></td>
                    <td class="fw-bold">${d.allocatedQuantity} ${escapeHtml(d.unit)}</td>
                    <td>${d.isReserved ? '<span class="badge bg-success">RESERVED</span>' : '<span class="badge bg-secondary">UNRESERVED</span>'}</td>
                `;
                depotsTbody.appendChild(tr);
            });
        }

        // Populate Vehicle Dropdown
        await populateVehicleSelect(plan.assignedVehicleId);

        // Fetch Simulated Route Itinerary
        fetchRoutePreview(planId);

    } catch (err) {
        stopsTbody.innerHTML = `<tr><td colspan="4" class="text-danger small py-2">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function populateVehicleSelect(currentAssignedVehicleId) {
    const sel = document.getElementById("select-plan-vehicle");
    if (!sel) return;

    sel.innerHTML = `<option value="">-- Choose Transport Vehicle --</option>`;

    try {
        const res = await fetch("/api/supply-operations/vehicles/available");
        if (!res.ok) return;
        const available = await res.json();

        (Array.isArray(available) ? available : []).forEach(v => {
            const opt = document.createElement("option");
            opt.value = v.vehicleId;
            opt.textContent = `${v.registrationNumber} - ${v.vehicleType} (Max: ${v.maxCargoWeightKg}kg / ${v.maxCargoVolumeM3}m³)`;
            if (currentAssignedVehicleId && v.vehicleId === currentAssignedVehicleId) {
                opt.selected = true;
            }
            sel.appendChild(opt);
        });
    } catch (e) {
        // Non-blocking
    }
}

async function fetchRoutePreview(planId) {
    const routeTbody = document.getElementById("plan-route-legs-tbody");
    const summaryText = document.getElementById("route-preview-summary-text");
    if (!routeTbody) return;

    try {
        const res = await fetch(`/api/supply-operations/plans/${planId}/route-preview`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const route = await res.json();

        if (summaryText) {
            summaryText.textContent = `Total: ${route.totalSimulatedDistanceKm?.toFixed(1) || 0} km | Est. Travel: ${route.totalSimulatedTravelTimeMinutes?.toFixed(0) || 0} min | Reachable: ${route.reachable ? 'YES' : 'NO'}`;
        }

        routeTbody.innerHTML = "";
        const stops = Array.isArray(route.orderedStops) ? route.orderedStops : [];
        if (stops.length === 0) {
            routeTbody.innerHTML = `<tr><td colspan="7" class="text-center py-2 text-muted">No route steps available.</td></tr>`;
            return;
        }

        stops.forEach(st => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td class="text-center fw-bold">${st.stopSequence}</td>
                <td class="fw-semibold">${escapeHtml(st.locationName || st.locationKey)}</td>
                <td><span class="badge bg-light text-dark border">${escapeHtml(st.stopType)}</span></td>
                <td>${(st.legDistanceKm || 0).toFixed(1)} km</td>
                <td>${(st.legTravelTimeMinutes || 0).toFixed(0)} min</td>
                <td class="text-muted small">${(st.cumulativeDistanceKm || 0).toFixed(1)} km (${(st.cumulativeTravelTimeMinutes || 0).toFixed(0)}m)</td>
                <td class="small">${escapeHtml(st.actionSummary || st.pathDescription || '-')}</td>
            `;
            routeTbody.appendChild(tr);
        });
    } catch (err) {
        routeTbody.innerHTML = `<tr><td colspan="7" class="text-muted small py-2">Simulation note: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function planActionValidate() {
    if (!currentInspectingPlanId) return;
    const fb = document.getElementById("plan-validation-feedback");
    if (!fb) return;

    fb.classList.remove("d-none");
    fb.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Validating plan constraints...`;

    try {
        const res = await fetch(`/api/supply-operations/plans/${currentInspectingPlanId}/validate`, { method: "POST" });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const val = await res.json();

        if (val.valid) {
            fb.innerHTML = `<div class="alert alert-success py-1 mb-0"><i class="bi bi-check-circle-fill me-1"></i>Plan is valid! Ready for officer approval and reservation lock.</div>`;
        } else {
            fb.innerHTML = `<div class="alert alert-danger py-1 mb-0"><i class="bi bi-x-circle-fill me-1"></i>Plan validation failed: ${(val.errors || []).join(', ')}</div>`;
        }
    } catch (err) {
        fb.innerHTML = `<div class="alert alert-danger py-1 mb-0"><i class="bi bi-wifi-off me-1"></i>Validation call failed: ${escapeHtml(err.message)}</div>`;
    }
}

function openPlanConfirmModal(actionType) {
    if (!currentInspectingPlanId) return;

    document.getElementById("plan-confirm-plan-id").value = currentInspectingPlanId;
    document.getElementById("plan-confirm-action-type").value = actionType;
    const title = document.getElementById("modal-plan-confirm-label");
    const header = document.getElementById("plan-confirm-header");
    const alertBox = document.getElementById("plan-confirm-alert");
    const reasonGroup = document.getElementById("plan-confirm-reason-group");
    const btnSubmit = document.getElementById("btn-submit-plan-confirm");
    const errBox = document.getElementById("plan-confirm-error-feedback");

    if (errBox) errBox.classList.add("d-none");
    document.getElementById("plan-confirm-reason").value = "";

    if (actionType === "APPROVE") {
        header.className = "modal-header bg-success text-white";
        title.innerHTML = `<i class="bi bi-check2-circle me-2"></i>Approve Delivery Plan #${currentInspectingPlanId}`;
        alertBox.className = "alert alert-success small py-2 mb-3";
        alertBox.innerHTML = `<strong>Commitment Warning:</strong> Approving commits and locks physical inventory reservations across contributing depots. It does NOT dispatch the mission yet.`;
        reasonGroup.classList.add("d-none");
        btnSubmit.className = "btn btn-sm btn-success fw-bold";
        btnSubmit.textContent = "Confirm Approval & Reserve Stock";
    } else if (actionType === "REJECT") {
        header.className = "modal-header bg-danger text-white";
        title.innerHTML = `<i class="bi bi-x-circle me-2"></i>Reject Delivery Plan #${currentInspectingPlanId}`;
        alertBox.className = "alert alert-danger small py-2 mb-3";
        alertBox.innerHTML = `Rejecting cancels this draft plan and does not affect warehouse inventory balances.`;
        reasonGroup.classList.remove("d-none");
        btnSubmit.className = "btn btn-sm btn-danger fw-bold";
        btnSubmit.textContent = "Confirm Rejection";
    } else if (actionType === "EXPIRE") {
        header.className = "modal-header bg-warning text-dark";
        title.innerHTML = `<i class="bi bi-hourglass-bottom me-2"></i>Expire Delivery Plan #${currentInspectingPlanId}`;
        alertBox.className = "alert alert-warning small py-2 mb-3";
        alertBox.innerHTML = `Expiring an approved plan releases any locked warehouse reservations back to available stock.`;
        reasonGroup.classList.remove("d-none");
        btnSubmit.className = "btn btn-sm btn-warning fw-bold text-dark";
        btnSubmit.textContent = "Confirm Expiration & Release Stock";
    }

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-plan-confirm"));
    modal.show();
}

async function submitPlanConfirm(e) {
    e.preventDefault();
    const planId = document.getElementById("plan-confirm-plan-id").value;
    const action = document.getElementById("plan-confirm-action-type").value;
    const officerName = document.getElementById("plan-confirm-officer").value || "LOGISTICS_OFFICER";
    const reason = document.getElementById("plan-confirm-reason").value;
    const btnSubmit = document.getElementById("btn-submit-plan-confirm");
    const errBox = document.getElementById("plan-confirm-error-feedback");

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Processing...`;
    if (errBox) errBox.classList.add("d-none");

    let url = `/api/supply-operations/plans/${planId}/approve`;
    let body = { officerName };
    if (action === "REJECT") {
        url = `/api/supply-operations/plans/${planId}/reject`;
        body = { reason: reason || "Rejected by logistics officer", officerName };
    } else if (action === "EXPIRE") {
        url = `/api/supply-operations/plans/${planId}/expire`;
        body = { reason: reason || "Expired by logistics officer", officerName };
    }

    try {
        const res = await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(body)
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-plan-confirm"));
        modal.hide();

        showSuppliesAlert(`Plan #${planId} successfully updated: ${action}!`);
        await loadDeliveryPlans();
        await loadDepotsAndStock();
        inspectPlan(planId);
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Action failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.textContent = "Confirm";
    }
}

async function checkCargoSuitability() {
    if (!currentInspectingPlanId) return;
    const vehId = document.getElementById("select-plan-vehicle").value;
    const disp = document.getElementById("cargo-suitability-display");
    if (!disp) return;

    if (!vehId) {
        disp.className = "border rounded p-2 bg-warning-subtle text-warning-emphasis small";
        disp.textContent = "Please select a vehicle from the dropdown first.";
        disp.classList.remove("d-none");
        return;
    }

    disp.className = "border rounded p-2 bg-light small";
    disp.classList.remove("d-none");
    disp.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Evaluating cargo fit...`;

    try {
        const res = await fetch(`/api/supply-operations/plans/${currentInspectingPlanId}/cargo-suitability/${vehId}`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const result = await res.json();

        const fitBadge = result.suitable
            ? `<span class="badge bg-success"><i class="bi bi-check-circle me-1"></i>SUITABLE FOR CARGO</span>`
            : `<span class="badge bg-danger"><i class="bi bi-x-circle me-1"></i>REJECTED: ${escapeHtml(result.rejectionReason || 'Exceeds limits')}</span>`;

        disp.innerHTML = `
            <div class="d-flex justify-content-between align-items-center mb-1">
                <strong>Vehicle: ${escapeHtml(result.vehicleRegistration)} (${escapeHtml(result.vehicleType)})</strong>
                ${fitBadge}
            </div>
            <div class="row g-2 text-muted">
                <div class="col-6">Weight: <strong>${result.totalCargoWeightKg?.toFixed(1)}</strong> / ${result.maxVehicleWeightKg} kg (${result.weightUtilizationPercent?.toFixed(1)}%)</div>
                <div class="col-6">Volume: <strong>${result.totalCargoVolumeM3?.toFixed(2)}</strong> / ${result.maxVehicleVolumeM3} m³ (${result.volumeUtilizationPercent?.toFixed(1)}%)</div>
            </div>
        `;
    } catch (err) {
        disp.innerHTML = `<span class="text-danger"><i class="bi bi-wifi-off me-1"></i>Evaluation failed: ${escapeHtml(err.message)}</span>`;
    }
}

async function assignVehicleToPlan() {
    if (!currentInspectingPlanId) return;
    const vehId = document.getElementById("select-plan-vehicle").value;
    if (!vehId) {
        alert("Please select a vehicle from the dropdown first.");
        return;
    }

    try {
        const res = await fetch(`/api/supply-operations/plans/${currentInspectingPlanId}/assign-vehicle`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ vehicleId: Number(vehId), officerName: "LOGISTICS_OFFICER" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        showSuppliesAlert(`Vehicle successfully assigned to Delivery Plan #${currentInspectingPlanId}!`);
        await loadDeliveryPlans();
        await loadFleetVehicles();
        inspectPlan(currentInspectingPlanId);
    } catch (err) {
        alert(`Vehicle assignment failed: ${err.message}`);
    }
}

async function releaseVehicleFromPlan() {
    if (!currentInspectingPlanId) return;

    if (!confirm("Are you sure you want to release the vehicle assigned to this plan?")) return;

    try {
        const res = await fetch(`/api/supply-operations/plans/${currentInspectingPlanId}/release-vehicle`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ reason: "Released by officer", officerName: "LOGISTICS_OFFICER" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        showSuppliesAlert(`Vehicle released from Plan #${currentInspectingPlanId}.`);
        await loadDeliveryPlans();
        await loadFleetVehicles();
        inspectPlan(currentInspectingPlanId);
    } catch (err) {
        alert(`Vehicle release failed: ${err.message}`);
    }
}

async function dispatchPlanMission() {
    if (!currentInspectingPlanId) return;

    if (!confirm(`Are you ready to DISPATCH Delivery Plan #${currentInspectingPlanId} as an active field DeliveryMission?`)) return;

    const btn = document.getElementById("btn-plan-dispatch");
    btn.disabled = true;
    btn.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Dispatching...`;

    try {
        const res = await fetch(`/api/supply-operations/plans/${currentInspectingPlanId}/dispatch`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ officerName: "LOGISTICS_DISPATCHER", notes: "Field deployment" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const mission = await res.json();
        showSuppliesAlert(`Plan #${currentInspectingPlanId} successfully DISPATCHED as Mission #${mission.missionId}!`);

        // Switch to Missions subtab and open mission command workspace
        const missionsTabBtn = document.getElementById("supplies-subtab-missions");
        if (missionsTabBtn) bootstrap.Tab.getOrCreateInstance(missionsTabBtn).show();

        await loadActiveMissions();
        await loadDeliveryPlans();
        await loadEligibleDemands();
        commandMission(mission.missionId);
    } catch (err) {
        alert(`Mission dispatch failed: ${err.message}`);
    } finally {
        btn.disabled = false;
        btn.innerHTML = `<i class="bi bi-send me-1"></i>Dispatch Mission`;
    }
}

/**
 * Opens the manual delivery plan reconfiguration panel, initializing the reusable
 * StopRouteEditorComponent with current plan parameters and depot inventories.
 */
async function openRejectAndCreatePlanPanel(planId) {
    if (!planId) return;
    const manualPanel = document.getElementById("manual-plan-panel");
    const container = document.getElementById("stop-route-editor-container");
    if (!manualPanel || !container) return;

    manualPanel.classList.remove("d-none");
    manualPanel.scrollIntoView({ behavior: "smooth", block: "start" });
    container.innerHTML = `<div class="text-center py-4 text-muted"><span class="spinner-border spinner-border-sm me-2"></span>Loading route stop editor and depot inventories...</div>`;

    try {
        const [planRes, depotsRes, zonesRes, eligibleRes] = await Promise.all([
            fetch(`/api/supply-operations/plans/${planId}`),
            fetch("/api/supply-operations/depots"),
            fetch("/api/zones"),
            fetch("/api/supply-operations/requests/eligible")
        ]);

        const plan = planRes.ok ? await planRes.json() : null;
        const depots = depotsRes.ok ? await depotsRes.json() : [];
        const zones = zonesRes.ok ? await zonesRes.json() : [];
        const eligible = eligibleRes.ok ? await eligibleRes.json() : [];

        // Build initial stops from inspecting plan
        let initialStops = [];
        let initialStartDepotId = null;

        if (plan) {
            if (plan.depotAllocations && plan.depotAllocations.length > 0) {
                initialStartDepotId = plan.depotAllocations[0].depotId;
            }
            if (plan.stops && plan.stops.length > 0) {
                initialStops = plan.stops.map((s, idx) => ({
                    stopSequence: s.stopSequence || (idx + 1),
                    zoneId: s.zoneId,
                    zoneName: s.zoneName,
                    allocations: (s.allocations || []).map(a => {
                        const rawType = a.supplyItemType || a.itemType || "FOOD_RATIONS";
                        const normType = (rawType === "MEDICAL_KITS" || rawType === "MEDICAL" || rawType === "MEDICAL_KIT") ? "MEDICAL_KIT" : rawType;
                        const depId = Number(a.depotId || a.sourceDepotId || a.supplyingDepotId || initialStartDepotId || (depots[0]?.depotId || 1));
                        return {
                            requestId: a.requestId,
                            supplyItemType: normType,
                            quantity: a.allocatedQuantity,
                            sourceDepotId: depId,
                            supplyingDepotId: depId
                        };
                    })
                }));
            }
        }

        if (!initialStartDepotId && depots.length > 0) {
            initialStartDepotId = depots[0].depotId;
        }

        // Initialize reusable StopRouteEditorComponent
        window.activeStopRouteEditor = new StopRouteEditorComponent({
            containerId: "stop-route-editor-container",
            mode: "SUPPLY",
            planId: planId,
            depots: depots,
            zones: zones,
            demands: eligible,
            initialStartDepotId: initialStartDepotId,
            initialStops: initialStops,
            onConfirm: async (payload) => {
                const res = await fetch(`/api/supply-operations/plans/${planId}/reject-and-create`, {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify(payload)
                });
                if (!res.ok) {
                    const err = await res.json().catch(() => ({}));
                    throw new Error(err.message || `HTTP ${res.status}`);
                }
                const newPlan = await res.json();
                manualPanel.classList.add("d-none");
                showSuppliesAlert(`Plan #${planId} rejected. Replacement draft Plan #${newPlan.planId} created successfully!`, "success");
                await loadDeliveryPlans();
                await inspectPlan(newPlan.planId);
            },
            onCancel: () => {
                manualPanel.classList.add("d-none");
            }
        });

    } catch (err) {
        container.innerHTML = `<div class="alert alert-danger small py-2"><i class="bi bi-x-circle me-1"></i>Failed to initialize stop editor: ${escapeHtml(err.message)}</div>`;
    }
}

/**
 * =========================================================================
 * Reusable Stop Route Editor Component
 * Governs multi-stop route construction, demand allocations, running totals,
 * Dijkstra path computation, and operational constraint checks.
 * Reusable across Supply Delivery Planning (Person 3) and Rescue & Evacuation (Person 2).
 * =========================================================================
 */
class StopRouteEditorComponent {
    constructor(options) {
        this.containerId = options.containerId;
        this.container = typeof this.containerId === "string" ? document.getElementById(this.containerId) : this.containerId;
        this.mode = options.mode || "SUPPLY"; // "SUPPLY" or "RESCUE"
        this.planId = options.planId || null;
        this.depots = Array.isArray(options.depots) ? options.depots : [];
        this.zones = Array.isArray(options.zones) ? options.zones : [];
        this.shelters = Array.isArray(options.shelters) ? options.shelters : [];
        this.demands = Array.isArray(options.demands) ? options.demands : [];
        this.startDepotId = options.initialStartDepotId || (this.depots[0]?.depotId || null);
        this.officerName = options.officerName || "LOGISTICS_OFFICER";
        this.reason = options.initialReason || "";
        this.onConfirm = options.onConfirm || (async () => {});
        this.onCancel = options.onCancel || (() => {});

        // Build internal stops list
        this.stops = [];
        if (Array.isArray(options.initialStops) && options.initialStops.length > 0) {
            this.stops = options.initialStops.map((st, sIdx) => ({
                id: "stop_" + Date.now() + "_" + Math.random().toString(36).substr(2, 5),
                stopSequence: sIdx + 1,
                zoneId: st.zoneId || (this.zones[0]?.zoneId || null),
                allocations: Array.isArray(st.allocations) && st.allocations.length > 0
                    ? st.allocations.map(a => {
                        const rawType = a.supplyItemType || a.itemType || "FOOD_RATIONS";
                        const normType = (rawType === "MEDICAL_KITS" || rawType === "MEDICAL" || rawType === "MEDICAL_KIT") ? "MEDICAL_KIT" : rawType;
                        const depId = Number(a.sourceDepotId || a.supplyingDepotId || a.depotId || this.startDepotId || (this.depots[0]?.depotId || 1));
                        return {
                            id: "alloc_" + Date.now() + "_" + Math.random().toString(36).substr(2, 5),
                            requestId: a.requestId || null,
                            supplyItemType: normType,
                            quantity: Number(a.quantity) || 1,
                            sourceDepotId: depId,
                            supplyingDepotId: depId
                        };
                    })
                    : []
            }));
        } else {
            // Default 1 stop
            this.stops.push({
                id: "stop_" + Date.now() + "_1",
                stopSequence: 1,
                zoneId: this.zones[0]?.zoneId || null,
                allocations: []
            });
        }

        this.render();
    }

    render() {
        if (!this.container) return;

        const isRescue = this.mode === "RESCUE";
        const titleIcon = isRescue ? "bi-life-preserver" : "bi-truck";
        const titleText = isRescue ? "Manual Rescue & Evacuation Route Builder" : "Manual Delivery Route & Allocation Builder";
        const modeBadge = isRescue ? "RESCUE MISSION BUILDER" : "SUPPLY MISSION BUILDER";

        let depotOptionsHtml = this.depots.map(d =>
            `<option value="${d.depotId}" ${Number(this.startDepotId) === Number(d.depotId) ? 'selected' : ''}>
                ${escapeHtml(d.depotName || d.locationName || 'Depot #' + d.depotId)} (${escapeHtml(d.locationName || '')})
            </option>`
        ).join("");

        this.container.innerHTML = `
            <div class="stop-route-editor border rounded p-3 bg-light">
                <div class="d-flex justify-content-between align-items-center border-bottom pb-2 mb-3">
                    <h6 class="fw-bold mb-0 text-primary">
                        <i class="bi ${titleIcon} me-2"></i>${titleText}
                    </h6>
                    <span class="badge bg-secondary font-monospace">${modeBadge}</span>
                </div>

                <!-- 1. Mission Parameters Row -->
                <div class="row g-2 mb-3 align-items-center">
                    <div class="col-md-6 col-12">
                        <label class="form-label small fw-bold text-dark mb-1">
                            <i class="bi bi-geo-alt me-1 text-danger"></i>1. Mission Start Node (Depot) <span class="text-danger">*</span>
                        </label>
                        <select id="sre-start-depot" class="form-select form-select-sm">
                            ${depotOptionsHtml}
                        </select>
                    </div>
                    <div class="col-md-6 col-12">
                        <label class="form-label small fw-bold text-dark mb-1">
                            <i class="bi bi-person-badge me-1 text-secondary"></i>Operating Officer / Actor <span class="text-danger">*</span>
                        </label>
                        <input type="text" id="sre-officer-name" class="form-control form-control-sm" value="${escapeHtml(this.officerName)}">
                    </div>
                </div>

                <!-- 2. Ordered Delivery Stops List -->
                <div class="mb-3">
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <label class="form-label small fw-bold text-dark mb-0">
                            <i class="bi bi-signpost-2 me-1 text-primary"></i>2. Ordered Stops Sequence (Dijkstra Traversal)
                        </label>
                        <button type="button" class="btn btn-sm btn-outline-primary" id="btn-sre-add-stop">
                            <i class="bi bi-plus-circle me-1"></i>Add Stop
                        </button>
                    </div>
                    <div id="sre-stops-container">
                        <!-- Populated by renderStops() -->
                    </div>
                </div>

                <!-- 3. Real-Time Operational Validation & Totals Bar -->
                <div class="card border border-info shadow-none mb-3">
                    <div class="card-header bg-info bg-opacity-10 py-1 px-3 d-flex justify-content-between align-items-center">
                        <span class="small fw-bold text-dark"><i class="bi bi-speedometer2 me-1 text-info"></i>3. Live Operational Totals &amp; Constraint Validation</span>
                        <span class="badge bg-info text-dark" id="sre-route-feasibility-badge">Evaluating...</span>
                    </div>
                    <div class="card-body p-2" id="sre-totals-bar">
                        <div class="small text-muted"><span class="spinner-border spinner-border-sm me-1"></span>Calculating route distance and inventory demands...</div>
                    </div>
                </div>

                <!-- 4. Mandatory Rejection & Manual Reason Box -->
                <div class="mb-3">
                    <label class="form-label small fw-bold text-dark mb-1">
                        <i class="bi bi-chat-left-text me-1 text-warning"></i>4. Rejection &amp; Manual Plan Rationale <span class="text-danger">*</span>
                    </label>
                    <textarea id="sre-reason" class="form-control form-control-sm" rows="2" placeholder="Mandatory: Specify operational justification for rejecting the prior plan and manually tailoring this route and sourcing (e.g. bypass blocked bridges, prioritize specific zones)...">${escapeHtml(this.reason)}</textarea>
                    <div class="form-text text-muted" style="font-size: 0.72rem;">Required audit trail entry recorded in authoritative delivery audit history.</div>
                </div>

                <!-- Error Feedback Box -->
                <div id="sre-error" class="alert alert-danger small py-2 d-none mb-3"></div>

                <!-- Actions -->
                <div class="d-flex justify-content-end gap-2 border-top pt-2">
                    <button type="button" class="btn btn-sm btn-outline-secondary" id="btn-sre-cancel">
                        <i class="bi bi-x-lg me-1"></i>Cancel
                    </button>
                    <button type="button" class="btn btn-sm btn-danger fw-bold" id="btn-sre-confirm">
                        <i class="bi bi-check2-circle me-1"></i>Confirm &amp; Create Replacement Plan
                    </button>
                </div>
            </div>
        `;

        this.bindEvents();
        this.renderStops();
        this.updateRunningTotals();
    }

    bindEvents() {
        const startDepotSel = document.getElementById("sre-start-depot");
        if (startDepotSel) {
            startDepotSel.addEventListener("change", (e) => {
                this.startDepotId = Number(e.target.value);
                this.updateRunningTotals();
            });
        }

        const officerInput = document.getElementById("sre-officer-name");
        if (officerInput) {
            officerInput.addEventListener("input", (e) => {
                this.officerName = e.target.value;
            });
        }

        const addStopBtn = document.getElementById("btn-sre-add-stop");
        if (addStopBtn) {
            addStopBtn.addEventListener("click", () => {
                this.addStop();
            });
        }

        const cancelBtn = document.getElementById("btn-sre-cancel");
        if (cancelBtn) {
            cancelBtn.addEventListener("click", () => {
                this.onCancel();
            });
        }

        const confirmBtn = document.getElementById("btn-sre-confirm");
        if (confirmBtn) {
            confirmBtn.addEventListener("click", () => {
                this.handleConfirm();
            });
        }
    }

    renderStops() {
        const container = document.getElementById("sre-stops-container");
        if (!container) return;

        container.innerHTML = "";
        if (this.stops.length === 0) {
            container.innerHTML = `<div class="text-center py-2 text-muted small">No stops configured. Click "+ Add Stop" above.</div>`;
            return;
        }

        this.stops.forEach((stop, sIdx) => {
            const card = document.createElement("div");
            card.className = "sre-stop-card p-3 mb-2";

            let zoneOptionsHtml = this.zones.map(z =>
                `<option value="${z.zoneId}" ${Number(stop.zoneId) === Number(z.zoneId) ? 'selected' : ''}>
                    ${escapeHtml(z.zoneName || z.name || 'Zone #' + z.zoneId)}
                </option>`
            ).join("");

            // Stop Allocations Table HTML
            let allocRowsHtml = "";
            (stop.allocations || []).forEach((alloc, aIdx) => {
                let demandOptions = `<option value="">-- Manual Sourcing --</option>`;
                this.demands.forEach(dem => {
                    const isDemSelected = Number(alloc.requestId) === Number(dem.requestId);
                    demandOptions += `<option value="${dem.requestId}" ${isDemSelected ? 'selected' : ''}>
                        Req #${dem.requestId} (${escapeHtml(dem.zoneName || '')}) - ${escapeHtml(dem.supplyItemType)} [Remaining: ${dem.remainingDemand} ${escapeHtml(dem.unit || '')}]
                    </option>`;
                });

                let depotOptions = this.depots.map(d => {
                    const currentDepotId = Number(alloc.sourceDepotId || alloc.supplyingDepotId || alloc.depotId || this.startDepotId);
                    return `<option value="${d.depotId}" ${currentDepotId === Number(d.depotId) ? 'selected' : ''}>
                        ${escapeHtml(d.depotName || d.locationName || 'Depot #' + d.depotId)}
                    </option>`;
                }).join("");

                allocRowsHtml += `
                    <tr>
                        <td style="width: 32%;">
                            <select class="form-select form-select-sm sre-alloc-demand" data-stop-idx="${sIdx}" data-alloc-idx="${aIdx}">
                                ${demandOptions}
                            </select>
                        </td>
                        <td style="width: 22%;">
                            <select class="form-select form-select-sm sre-alloc-item" data-stop-idx="${sIdx}" data-alloc-idx="${aIdx}">
                                <option value="FOOD_RATIONS" ${alloc.supplyItemType === 'FOOD_RATIONS' ? 'selected' : ''}>FOOD_RATIONS</option>
                                <option value="POTABLE_WATER" ${alloc.supplyItemType === 'POTABLE_WATER' ? 'selected' : ''}>POTABLE_WATER</option>
                                <option value="MEDICAL_KIT" ${(alloc.supplyItemType === 'MEDICAL_KIT' || alloc.supplyItemType === 'MEDICAL_KITS') ? 'selected' : ''}>MEDICAL_KIT</option>
                            </select>
                        </td>
                        <td style="width: 18%;">
                            <input type="number" min="0.1" step="0.5" class="form-control form-control-sm sre-alloc-qty" data-stop-idx="${sIdx}" data-alloc-idx="${aIdx}" value="${alloc.quantity}">
                        </td>
                        <td style="width: 23%;">
                            <select class="form-select form-select-sm sre-alloc-depot" data-stop-idx="${sIdx}" data-alloc-idx="${aIdx}">
                                ${depotOptions}
                            </select>
                        </td>
                        <td style="width: 5%;" class="text-center">
                            <button type="button" class="btn btn-sm btn-outline-danger p-1 sre-remove-alloc" data-stop-idx="${sIdx}" data-alloc-idx="${aIdx}" title="Remove Item">
                                <i class="bi bi-trash"></i>
                            </button>
                        </td>
                    </tr>
                `;
            });

            card.innerHTML = `
                <div class="d-flex justify-content-between align-items-center mb-2">
                    <div class="d-flex align-items-center gap-2">
                        <span class="badge bg-primary font-monospace">Stop #${sIdx + 1}</span>
                        <div class="d-flex align-items-center gap-1">
                            <label class="form-label small fw-bold text-dark mb-0 me-1">Zone:</label>
                            <select class="form-select form-select-sm sre-stop-zone" data-stop-idx="${sIdx}" style="min-width: 160px;">
                                ${zoneOptionsHtml}
                            </select>
                        </div>
                    </div>
                    <div class="btn-group btn-group-sm">
                        <button type="button" class="btn btn-outline-secondary sre-move-up" data-stop-idx="${sIdx}" ${sIdx === 0 ? 'disabled' : ''} title="Move Earlier">
                            <i class="bi bi-arrow-up"></i>
                        </button>
                        <button type="button" class="btn btn-outline-secondary sre-move-down" data-stop-idx="${sIdx}" ${sIdx === this.stops.length - 1 ? 'disabled' : ''} title="Move Later">
                            <i class="bi bi-arrow-down"></i>
                        </button>
                        <button type="button" class="btn btn-outline-danger sre-remove-stop" data-stop-idx="${sIdx}" ${this.stops.length <= 1 ? 'disabled' : ''} title="Remove Stop">
                            <i class="bi bi-x-lg"></i>
                        </button>
                    </div>
                </div>

                <!-- Allocations table -->
                <div class="border rounded p-2 bg-white">
                    <div class="d-flex justify-content-between align-items-center mb-1">
                        <span class="small fw-semibold text-muted"><i class="bi bi-box-seam me-1"></i>Allocated Relief Supplies for Stop #${sIdx + 1}</span>
                        <button type="button" class="btn btn-sm btn-link p-0 text-decoration-none sre-add-alloc" data-stop-idx="${sIdx}">
                            <i class="bi bi-plus me-1"></i>Add Item
                        </button>
                    </div>
                    <div class="table-responsive">
                        <table class="table table-sm table-borderless align-middle mb-0 small">
                            <thead class="table-light">
                                <tr>
                                    <th>Linked Demand Request</th>
                                    <th>Item Type</th>
                                    <th>Quantity</th>
                                    <th>Supplying Depot</th>
                                    <th></th>
                                </tr>
                            </thead>
                            <tbody>
                                ${allocRowsHtml || `<tr><td colspan="5" class="text-center text-muted py-1">No items allocated to this stop yet. Click "+ Add Item" above.</td></tr>`}
                            </tbody>
                        </table>
                    </div>
                </div>
            `;

            container.appendChild(card);
        });

        this.bindStopEvents();
    }

    bindStopEvents() {
        const container = document.getElementById("sre-stops-container");
        if (!container) return;

        // Zone changes
        container.querySelectorAll(".sre-stop-zone").forEach(sel => {
            sel.addEventListener("change", (e) => {
                const sIdx = Number(e.target.getAttribute("data-stop-idx"));
                this.stops[sIdx].zoneId = Number(e.target.value);
                this.updateRunningTotals();
            });
        });

        // Move Up
        container.querySelectorAll(".sre-move-up").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const sIdx = Number(e.currentTarget.getAttribute("data-stop-idx"));
                if (sIdx > 0) {
                    const temp = this.stops[sIdx];
                    this.stops[sIdx] = this.stops[sIdx - 1];
                    this.stops[sIdx - 1] = temp;
                    this.renderStops();
                    this.updateRunningTotals();
                }
            });
        });

        // Move Down
        container.querySelectorAll(".sre-move-down").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const sIdx = Number(e.currentTarget.getAttribute("data-stop-idx"));
                if (sIdx < this.stops.length - 1) {
                    const temp = this.stops[sIdx];
                    this.stops[sIdx] = this.stops[sIdx + 1];
                    this.stops[sIdx + 1] = temp;
                    this.renderStops();
                    this.updateRunningTotals();
                }
            });
        });

        // Remove Stop
        container.querySelectorAll(".sre-remove-stop").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const sIdx = Number(e.currentTarget.getAttribute("data-stop-idx"));
                if (this.stops.length > 1) {
                    this.stops.splice(sIdx, 1);
                    this.renderStops();
                    this.updateRunningTotals();
                }
            });
        });

        // Add Allocation
        container.querySelectorAll(".sre-add-alloc").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const sIdx = Number(e.currentTarget.getAttribute("data-stop-idx"));
                if (!this.stops[sIdx].allocations) this.stops[sIdx].allocations = [];
                const defDepot = Number(this.startDepotId || (this.depots[0]?.depotId || 1));
                this.stops[sIdx].allocations.push({
                    id: "alloc_" + Date.now() + "_" + Math.random().toString(36).substr(2, 5),
                    requestId: null,
                    supplyItemType: "FOOD_RATIONS",
                    quantity: 10,
                    sourceDepotId: defDepot,
                    supplyingDepotId: defDepot
                });
                this.renderStops();
                this.updateRunningTotals();
            });
        });

        // Demand selection change
        container.querySelectorAll(".sre-alloc-demand").forEach(sel => {
            sel.addEventListener("change", (e) => {
                const sIdx = Number(e.target.getAttribute("data-stop-idx"));
                const aIdx = Number(e.target.getAttribute("data-alloc-idx"));
                const reqId = e.target.value ? Number(e.target.value) : null;
                this.stops[sIdx].allocations[aIdx].requestId = reqId;

                if (reqId) {
                    const match = this.demands.find(d => Number(d.requestId) === reqId);
                    if (match) {
                        const rawType = match.supplyItemType || match.itemType || "";
                        const normType = (rawType === "MEDICAL_KITS" || rawType === "MEDICAL" || rawType === "MEDICAL_KIT") ? "MEDICAL_KIT" : (rawType || "FOOD_RATIONS");
                        this.stops[sIdx].allocations[aIdx].supplyItemType = normType;
                        this.stops[sIdx].allocations[aIdx].quantity = Number(match.remainingDemand) || 10;
                    }
                }
                this.renderStops();
                this.updateRunningTotals();
            });
        });

        // Supply item change
        container.querySelectorAll(".sre-alloc-item").forEach(sel => {
            sel.addEventListener("change", (e) => {
                const sIdx = Number(e.target.getAttribute("data-stop-idx"));
                const aIdx = Number(e.target.getAttribute("data-alloc-idx"));
                const rawVal = e.target.value;
                const normVal = (rawVal === "MEDICAL_KITS" || rawVal === "MEDICAL" || rawVal === "MEDICAL_KIT") ? "MEDICAL_KIT" : rawVal;
                this.stops[sIdx].allocations[aIdx].supplyItemType = normVal;
                this.updateRunningTotals();
            });
        });

        // Quantity change
        container.querySelectorAll(".sre-alloc-qty").forEach(inp => {
            inp.addEventListener("input", (e) => {
                const sIdx = Number(e.target.getAttribute("data-stop-idx"));
                const aIdx = Number(e.target.getAttribute("data-alloc-idx"));
                this.stops[sIdx].allocations[aIdx].quantity = Number(e.target.value) || 0;
                this.updateRunningTotals();
            });
        });

        // Supplying depot change
        container.querySelectorAll(".sre-alloc-depot").forEach(sel => {
            sel.addEventListener("change", (e) => {
                const sIdx = Number(e.target.getAttribute("data-stop-idx"));
                const aIdx = Number(e.target.getAttribute("data-alloc-idx"));
                const dVal = Number(e.target.value);
                this.stops[sIdx].allocations[aIdx].sourceDepotId = dVal;
                this.stops[sIdx].allocations[aIdx].supplyingDepotId = dVal;
                this.updateRunningTotals();
            });
        });

        // Remove allocation
        container.querySelectorAll(".sre-remove-alloc").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const sIdx = Number(e.currentTarget.getAttribute("data-stop-idx"));
                const aIdx = Number(e.currentTarget.getAttribute("data-alloc-idx"));
                this.stops[sIdx].allocations.splice(aIdx, 1);
                this.renderStops();
                this.updateRunningTotals();
            });
        });
    }

    addStop() {
        const nextSeq = this.stops.length + 1;
        const defaultZone = this.zones[Math.min(nextSeq - 1, this.zones.length - 1)] || this.zones[0];
        this.stops.push({
            id: "stop_" + Date.now() + "_" + nextSeq,
            stopSequence: nextSeq,
            zoneId: defaultZone?.zoneId || null,
            allocations: []
        });
        this.renderStops();
        this.updateRunningTotals();
    }

    async updateRunningTotals() {
        const bar = document.getElementById("sre-totals-bar");
        const statusBadge = document.getElementById("sre-route-feasibility-badge");
        if (!bar) return;

        // 1. Calculate stock needed per depot vs available
        const depotDemandMap = {};
        let totalCargoWeight = 0;

        this.stops.forEach(s => {
            (s.allocations || []).forEach(a => {
                const dId = Number(a.sourceDepotId || a.supplyingDepotId || a.depotId || this.startDepotId);
                const rawItem = a.supplyItemType || a.itemType || "FOOD_RATIONS";
                const item = (rawItem === "MEDICAL_KITS" || rawItem === "MEDICAL" || rawItem === "MEDICAL_KIT") ? "MEDICAL_KIT" : rawItem;
                const qty = Number(a.quantity) || 0;

                if (!depotDemandMap[dId]) {
                    const depObj = this.depots.find(d => Number(d.depotId) === Number(dId));
                    depotDemandMap[dId] = {
                        name: depObj ? (depObj.depotName || depObj.locationName || 'Depot #' + dId) : 'Depot #' + dId,
                        depotObj: depObj,
                        items: {}
                    };
                }
                depotDemandMap[dId].items[item] = (depotDemandMap[dId].items[item] || 0) + qty;

                // Cargo weight in kg (CargoLoad constants: Food=1.0kg, Water=1.0kg, Med=2.0kg)
                if (item === "FOOD_RATIONS") totalCargoWeight += qty * 1.0;
                else if (item === "POTABLE_WATER") totalCargoWeight += qty * 1.0;
                else if (item === "MEDICAL_KIT") totalCargoWeight += qty * 2.0;
            });
        });

        let stockBadgesHtml = "";
        let hasStockShortage = false;

        Object.keys(depotDemandMap).forEach(dId => {
            const entry = depotDemandMap[dId];
            Object.keys(entry.items).forEach(item => {
                const needed = entry.items[item];
                let avail = 0;
                let unit = "units";
                if (entry.depotObj && Array.isArray(entry.depotObj.inventories)) {
                    const inv = entry.depotObj.inventories.find(i =>
                        i.supplyItemType === item ||
                        (item === "MEDICAL_KIT" && (i.supplyItemType === "MEDICAL_KIT" || i.supplyItemType === "MEDICAL_KITS"))
                    );
                    if (inv) {
                        avail = Number(inv.availableQuantity) || 0;
                        if (inv.unit) unit = inv.unit;
                    }
                }
                if (unit === "units") {
                    if (item === "FOOD_RATIONS") unit = "packets";
                    else if (item === "POTABLE_WATER") unit = "litres";
                    else if (item === "MEDICAL_KIT") unit = "kits";
                }

                const isShortage = needed > avail;
                if (isShortage) hasStockShortage = true;
                const shortage = needed - avail;

                const statusText = isShortage
                    ? `Req: ${needed.toFixed(0)} / Avail: ${avail.toFixed(0)} ${unit} (SHORTAGE: ${shortage.toFixed(0)} ${unit})`
                    : `Req: ${needed.toFixed(0)} / Avail: ${avail.toFixed(0)} ${unit}`;

                stockBadgesHtml += `
                    <span class="badge ${isShortage ? 'bg-danger text-white' : 'bg-success-subtle text-success border border-success-subtle'} me-1 mb-1 font-monospace" title="${isShortage ? 'Stock Shortage Detected!' : 'Stock Available'}">
                        <i class="bi ${isShortage ? 'bi-exclamation-triangle-fill' : 'bi-check-circle-fill'} me-1"></i>
                        ${escapeHtml(entry.name)} [${escapeHtml(item)}]: ${statusText}
                    </span>
                `;
            });
        });

        if (!stockBadgesHtml) {
            stockBadgesHtml = `<span class="badge bg-light text-muted border me-1 mb-1 font-monospace">No items allocated</span>`;
        }

        // 2. Cargo Capacity Badge
        const capacityBadgeHtml = `
            <span class="badge bg-light text-dark border me-1 mb-1 font-monospace">
                <i class="bi bi-truck me-1 text-primary"></i>Cargo: <strong>${totalCargoWeight.toFixed(1)}</strong> kg (Standard Truck: ~1500 kg max)
            </span>
        `;

        // 3. Dijkstra Route Distance & Time Calculation
        let routeHtml = `<span class="spinner-border spinner-border-sm me-1 text-info"></span>Calculating path...`;
        let routeBlocked = false;
        let routeBlockMsg = "";
        let totalDistKm = 0;
        let totalTimeMin = 0;

        // Build location chain
        const startDepotObj = this.depots.find(d => Number(d.depotId) === Number(this.startDepotId));
        const startLocationName = startDepotObj ? (startDepotObj.locationName || startDepotObj.depotName) : "Depot 1";

        const locChain = [startLocationName];
        this.stops.forEach(s => {
            const zObj = this.zones.find(z => Number(z.zoneId) === Number(s.zoneId));
            locChain.push(zObj ? (zObj.zoneName || zObj.name) : "Zone " + s.zoneId);
        });

        // Compute legs
        try {
            for (let i = 0; i < locChain.length - 1; i++) {
                const from = locChain[i];
                const to = locChain[i + 1];
                if (from === to) continue;

                const res = await fetch(`/api/supply-operations/road-network/shortest-path?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
                if (res.ok) {
                    const leg = await res.json();
                    if (!leg.reachable) {
                        routeBlocked = true;
                        routeBlockMsg = leg.errorMessage || `Unreachable between ${from} and ${to}`;
                        break;
                    }
                    totalDistKm += Number(leg.totalDistanceKm) || 0;
                    totalTimeMin += Number(leg.totalTravelTimeMinutes) || 0;
                }
            }

            if (routeBlocked) {
                routeHtml = `
                    <span class="badge bg-danger text-white me-1 mb-1 font-monospace">
                        <i class="bi bi-slash-circle me-1"></i>BLOCKED / UNREACHABLE: ${escapeHtml(routeBlockMsg)}
                    </span>
                `;
            } else {
                routeHtml = `
                    <span class="badge bg-primary-subtle text-primary border border-primary-subtle me-1 mb-1 font-monospace">
                        <i class="bi bi-signpost-split me-1"></i>Distance: <strong>${totalDistKm.toFixed(1)}</strong> km | Est. Travel Time: <strong>~${totalTimeMin.toFixed(0)}</strong> min
                    </span>
                `;
            }
        } catch (e) {
            routeHtml = `<span class="badge bg-warning-subtle text-dark border me-1 mb-1 font-monospace"><i class="bi bi-question-circle me-1"></i>Route simulation pending: ${escapeHtml(e.message)}</span>`;
        }

        // Update Feasibility status badge
        if (statusBadge) {
            if (hasStockShortage) {
                statusBadge.textContent = "STOCK SHORTAGE";
                statusBadge.className = "badge bg-danger";
            } else if (routeBlocked) {
                statusBadge.textContent = "ROUTE BLOCKED";
                statusBadge.className = "badge bg-danger";
            } else {
                statusBadge.textContent = "FEASIBLE";
                statusBadge.className = "badge bg-success";
            }
        }

        bar.innerHTML = `
            <div class="d-flex flex-wrap align-items-center">
                <div class="me-3 mb-1"><strong class="small text-dark">Depot Stock:</strong></div>
                <div class="d-flex flex-wrap align-items-center">${stockBadgesHtml}</div>
            </div>
            <div class="d-flex flex-wrap align-items-center mt-2 pt-2 border-top">
                <div class="me-3 mb-1"><strong class="small text-dark">Route &amp; Vehicle:</strong></div>
                <div class="d-flex flex-wrap align-items-center">
                    ${capacityBadgeHtml}
                    ${routeHtml}
                </div>
            </div>
        `;
    }

    async handleConfirm() {
        const errBox = document.getElementById("sre-error");
        if (!errBox) return;

        errBox.classList.add("d-none");
        const reason = (document.getElementById("sre-reason")?.value || "").trim();
        const officerName = (document.getElementById("sre-officer-name")?.value || "").trim() || this.officerName || "LOGISTICS_OFFICER";

        if (!reason) {
            errBox.classList.remove("d-none");
            errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Rejection and replanning reason is required.`;
            document.getElementById("sre-reason")?.focus();
            return;
        }

        if (this.stops.length === 0) {
            errBox.classList.remove("d-none");
            errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>At least one delivery stop must be specified.`;
            return;
        }

        for (let i = 0; i < this.stops.length; i++) {
            const st = this.stops[i];
            if (!st.zoneId) {
                errBox.classList.remove("d-none");
                errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Stop #${i + 1} must have a valid zone selected.`;
                return;
            }
            if (this.mode === "SUPPLY") {
                if (!st.allocations || st.allocations.length === 0) {
                    errBox.classList.remove("d-none");
                    errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Stop #${i + 1} must have at least one supply demand allocation.`;
                    return;
                }
                for (let j = 0; j < st.allocations.length; j++) {
                    const a = st.allocations[j];
                    if (!a.quantity || a.quantity <= 0) {
                        errBox.classList.remove("d-none");
                        errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Stop #${i + 1} Item #${j + 1} quantity must be greater than 0.`;
                        return;
                    }
                    const depId = Number(a.sourceDepotId || a.supplyingDepotId || a.depotId || this.startDepotId);
                    if (!depId) {
                        errBox.classList.remove("d-none");
                        errBox.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Stop #${i + 1} Item #${j + 1} must specify a supplying depot.`;
                        return;
                    }
                }
            }
        }

        const payload = {
            reason: reason,
            officerName: officerName,
            startDepotId: Number(this.startDepotId),
            notes: "Manual reconfiguration via Stop Route Editor",
            rejectionNotes: "Manual reconfiguration via Stop Route Editor",
            stops: this.stops.map((s, idx) => ({
                stopSequence: idx + 1,
                zoneId: Number(s.zoneId),
                allocations: (s.allocations || []).map(a => {
                    const depId = Number(a.sourceDepotId || a.supplyingDepotId || a.depotId || this.startDepotId);
                    const rawType = a.supplyItemType || a.itemType || "FOOD_RATIONS";
                    const itemTypeStr = (rawType === "MEDICAL_KITS" || rawType === "MEDICAL" || rawType === "MEDICAL_KIT")
                        ? "MEDICAL_KIT"
                        : rawType;
                    return {
                        requestId: a.requestId ? Number(a.requestId) : null,
                        supplyItemType: itemTypeStr,
                        itemType: itemTypeStr,
                        quantity: Number(a.quantity),
                        sourceDepotId: depId,
                        supplyingDepotId: depId,
                        notes: a.notes || "Manual Stop Allocation"
                    };
                })
            }))
        };

        const confirmBtn = document.getElementById("btn-sre-confirm");
        const origText = confirmBtn.innerHTML;
        confirmBtn.disabled = true;
        confirmBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Validating &amp; Creating Plan...`;

        try {
            await this.onConfirm(payload);
        } catch (err) {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = origText;
            errBox.classList.remove("d-none");
            errBox.innerHTML = `<i class="bi bi-slash-circle me-1"></i><strong>Plan Creation Refused:</strong> ${escapeHtml(err.message)}`;
        }
    }
}
window.StopRouteEditorComponent = StopRouteEditorComponent;

/**
 * 4. TRANSPORT FLEET MANAGEMENT
 */
async function loadFleetVehicles() {
    const tbody = document.getElementById("fleet-tbody");
    if (!tbody) return;

    try {
        const res = await fetch("/api/supply-operations/vehicles");
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const vehicles = await res.json();
        availableVehiclesCache = Array.isArray(vehicles) ? vehicles : [];

        tbody.innerHTML = "";
        if (availableVehiclesCache.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" class="text-center py-3 text-muted">No delivery vehicles registered in the fleet. Click "Register New Vehicle" to add one.</td></tr>`;
            return;
        }

        availableVehiclesCache.forEach(v => {
            const activeBadge = v.active
                ? `<span class="badge bg-success">ACTIVE</span>`
                : `<span class="badge bg-secondary">INACTIVE</span>`;

            const availBadge = v.available
                ? `<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle"><i class="bi bi-check-circle me-1"></i>AVAILABLE</span>`
                : `<span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle"><i class="bi bi-lock me-1"></i>ASSIGNED</span>`;

            const isBoat = v.vehicleType === "BOAT";
            const typeBadge = isBoat
                ? `<span class="badge bg-primary font-monospace"><i class="bi bi-water me-1"></i>BOAT</span>`
                : `<span class="badge bg-light text-dark border">${escapeHtml(v.vehicleType)}</span>`;

            const weightDisplay = isBoat
                ? `<span class="fw-semibold text-primary">${v.passengerCapacity || 8} Evacuees</span>`
                : `${v.maxCargoWeightKg} kg`;

            const volumeDisplay = isBoat
                ? `Draft: ${v.draftDepthMeters != null ? v.draftDepthMeters + 'm' : '0.4m'}`
                : `${v.maxCargoVolumeM3} m³`;

            const descText = v.name && v.name !== v.registrationNumber
                ? `<strong>${escapeHtml(v.name)}</strong>${v.description ? ' - ' + escapeHtml(v.description) : ''}`
                : escapeHtml(v.description || '-');

            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td class="fw-bold font-monospace">#${escapeHtml(v.vehicleId)}</td>
                <td class="fw-bold text-dark">${escapeHtml(v.registrationNumber)}</td>
                <td>${typeBadge}</td>
                <td>${weightDisplay}</td>
                <td>${volumeDisplay}</td>
                <td>${activeBadge}</td>
                <td>${availBadge}</td>
                <td class="small text-muted">${descText}</td>
                <td class="text-center">
                    <button type="button" class="btn btn-sm ${v.active ? 'btn-outline-warning text-dark' : 'btn-outline-success'} btn-toggle-vehicle" data-id="${escapeHtml(v.vehicleId)}" data-active="${v.active}">
                        ${v.active ? '<i class="bi bi-pause-circle me-1"></i>Deactivate' : '<i class="bi bi-play-circle me-1"></i>Activate'}
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        tbody.querySelectorAll(".btn-toggle-vehicle").forEach(btn => {
            btn.addEventListener("click", async (e) => {
                const id = Number(e.currentTarget.getAttribute("data-id"));
                const isActive = e.currentTarget.getAttribute("data-active") === "true";
                const endpoint = isActive ? "deactivate" : "activate";

                try {
                    const res = await fetch(`/api/supply-operations/vehicles/${id}/${endpoint}`, { method: "POST" });
                    if (!res.ok) throw new Error(`HTTP ${res.status}`);
                    await loadFleetVehicles();
                } catch (err) {
                    alert(`Failed to ${endpoint} vehicle: ${err.message}`);
                }
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Failed to query vehicles: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function submitRegisterVehicle(e) {
    e.preventDefault();
    const registrationNumber = document.getElementById("veh-input-reg").value.trim();
    const vehicleType = document.getElementById("veh-input-type").value;
    const isBoat = vehicleType === "BOAT";
    const description = document.getElementById("veh-input-desc").value.trim();
    const errBox = document.getElementById("veh-error-feedback");
    const btnSubmit = document.getElementById("btn-submit-register-vehicle");

    let payload = { registrationNumber, vehicleType, description };

    if (isBoat) {
        const boatName = document.getElementById("veh-input-boat-name").value.trim() || registrationNumber;
        const passengerCapacity = parseInt(document.getElementById("veh-input-passenger-capacity").value, 10);
        const draftDepthMeters = parseFloat(document.getElementById("veh-input-draft-depth").value);
        const swiftWaterCapable = document.getElementById("veh-input-swift-water").value === "true";

        if (!registrationNumber || isNaN(passengerCapacity) || passengerCapacity <= 0) {
            if (errBox) {
                errBox.textContent = "Please provide valid registration number and passenger capacity (>0) for the boat.";
                errBox.classList.remove("d-none");
            }
            return;
        }

        payload.name = boatName;
        payload.passengerCapacity = passengerCapacity;
        payload.draftDepthMeters = isNaN(draftDepthMeters) ? 0.4 : draftDepthMeters;
        payload.swiftWaterCapable = swiftWaterCapable;
        payload.maxCargoWeightKg = Math.max(500.0, passengerCapacity * 80.0);
        payload.maxCargoVolumeM3 = 2.0;
    } else {
        const maxCargoWeightKg = parseFloat(document.getElementById("veh-input-weight").value);
        const maxCargoVolumeM3 = parseFloat(document.getElementById("veh-input-volume").value);

        if (!registrationNumber || isNaN(maxCargoWeightKg) || maxCargoWeightKg <= 0 || isNaN(maxCargoVolumeM3) || maxCargoVolumeM3 <= 0) {
            if (errBox) {
                errBox.textContent = "Please provide valid registration, weight (>0), and volume (>0).";
                errBox.classList.remove("d-none");
            }
            return;
        }
        payload.maxCargoWeightKg = maxCargoWeightKg;
        payload.maxCargoVolumeM3 = maxCargoVolumeM3;
    }

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Saving...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch("/api/supply-operations/vehicles", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-register-vehicle"));
        modal.hide();

        showSuppliesAlert(`Transport vehicle '${registrationNumber}' (${vehicleType}) registered successfully!`);
        await loadFleetVehicles();
        if (typeof loadDemoResources === "function") {
            loadDemoResources();
        }
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Registration failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-save me-1"></i>Register Vehicle`;
    }
}

/**
 * 5. ACTIVE DELIVERY MISSIONS & EXECUTION (PHASE 6)
 */
async function loadActiveMissions() {
    const tbody = document.getElementById("missions-tbody");
    if (!tbody) return;

    const statusFilter = document.getElementById("filter-mission-status")?.value;
    let url = "/api/supply-operations/missions";
    if (statusFilter) url += `?status=${encodeURIComponent(statusFilter)}`;

    try {
        const res = await fetch(url);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const missions = await res.json();

        tbody.innerHTML = "";
        const list = Array.isArray(missions) ? missions : [];
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" class="text-center py-3 text-muted">No delivery missions found matching criteria.</td></tr>`;
            return;
        }

        list.forEach(m => {
            let statusBadge = `<span class="badge bg-secondary font-monospace">${escapeHtml(m.deliveryStatus)}</span>`;
            if (m.deliveryStatus === "DISPATCHED") statusBadge = `<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle font-monospace"><i class="bi bi-send me-1"></i>DISPATCHED</span>`;
            else if (m.deliveryStatus === "IN_TRANSIT") statusBadge = `<span class="badge bg-primary font-monospace"><i class="bi bi-truck me-1"></i>IN_TRANSIT</span>`;
            else if (m.deliveryStatus === "DELIVERED") statusBadge = `<span class="badge bg-success font-monospace"><i class="bi bi-check2-all me-1"></i>DELIVERED</span>`;
            else if (m.deliveryStatus === "CANCELLED") statusBadge = `<span class="badge bg-dark font-monospace"><i class="bi bi-slash-circle me-1"></i>CANCELLED</span>`;

            const vehicleText = m.assignedVehicleRegistration
                ? `<span class="fw-semibold">${escapeHtml(m.assignedVehicleRegistration)}</span> <span class="text-muted tiny">(${escapeHtml(m.assignedVehicleType)})</span>`
                : `<span class="text-muted fst-italic">None</span>`;

            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td class="fw-bold font-monospace">#${escapeHtml(m.missionId)}</td>
                <td class="fw-bold font-monospace">Plan #${escapeHtml(m.planId)}</td>
                <td>${statusBadge}</td>
                <td>${vehicleText}</td>
                <td class="small text-muted">${formatTimestamp(m.dispatchTime)}</td>
                <td class="small text-muted">${formatTimestamp(m.completionTime)}</td>
                <td><span class="fw-bold text-success">${m.deliveredStops || 0}</span> / ${m.totalStops || 0} stops${m.failedStops > 0 ? ' <span class="badge bg-danger ms-1">' + m.failedStops + ' failed</span>' : ''}</td>
                <td><span class="badge bg-light text-dark border font-monospace">${m.recordsCount || 0} drops</span></td>
                <td class="text-center">
                    <button type="button" class="btn btn-sm btn-outline-danger btn-command-mission" data-id="${escapeHtml(m.missionId)}">
                        <i class="bi bi-broadcast me-1"></i>Command
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        tbody.querySelectorAll(".btn-command-mission").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const id = Number(e.currentTarget.getAttribute("data-id"));
                commandMission(id);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Failed to query missions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function commandMission(missionId) {
    currentCommandMissionId = missionId;
    const ws = document.getElementById("mission-command-workspace");
    if (!ws) return;

    ws.classList.remove("d-none");
    ws.scrollIntoView({ behavior: "smooth", block: "start" });

    const subtitle = document.getElementById("delivery-mission-workspace-subtitle") || ws.querySelector("#mission-workspace-subtitle");
    if (subtitle) {
        subtitle.textContent = `Commanding Mission #${missionId}`;
    }
    const badge = document.getElementById("mission-workspace-status-badge");
    const stopsTbody = document.getElementById("mission-stops-tbody");
    const delivTbody = document.getElementById("mission-deliveries-tbody");

    stopsTbody.innerHTML = `<tr><td colspan="7" class="text-center py-2 text-muted"><span class="spinner-border spinner-border-sm me-1"></span>Loading stops...</td></tr>`;

    try {
        const res = await fetch(`/api/supply-operations/missions/${missionId}`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const m = await res.json();

        badge.textContent = m.deliveryStatus || "DISPATCHED";
        badge.className = `badge fs-6 font-monospace ${
            m.deliveryStatus === 'DELIVERED' ? 'bg-success' :
            m.deliveryStatus === 'IN_TRANSIT' ? 'bg-primary' :
            m.deliveryStatus === 'CANCELLED' ? 'bg-dark' : 'bg-info-subtle text-info-emphasis border'
        }`;

        // Configure Stage Buttons
        const isDispatched = m.deliveryStatus === "DISPATCHED";
        const isInTransit = m.deliveryStatus === "IN_TRANSIT";
        const isTerminal = m.deliveryStatus === "DELIVERED" || m.deliveryStatus === "CANCELLED";

        document.getElementById("btn-mission-start").disabled = !isDispatched;
        document.getElementById("btn-mission-cancel").disabled = isTerminal;

        // Render Stops
        const stopsRes = await fetch(`/api/supply-operations/missions/${missionId}/stops`);
        const stops = stopsRes.ok ? await stopsRes.json() : [];

        stopsTbody.innerHTML = "";
        const allStopsTerminal = stops.length > 0 && stops.every(s => s.status === "DELIVERED" || s.status === "FAILED");
        document.getElementById("btn-mission-complete").disabled = !(isInTransit && allStopsTerminal);

        if (stops.length === 0) {
            stopsTbody.innerHTML = `<tr><td colspan="7" class="text-center py-2 text-muted">No stops associated with this mission.</td></tr>`;
        } else {
            let foundNextPending = false;

            stops.forEach(s => {
                const isArrived = s.status === "ARRIVED";
                const isDelivered = s.status === "DELIVERED";
                const isFailed = s.status === "FAILED";
                const isPending = s.status === "PENDING" || s.status === "PLANNED";

                const canOperateStops = isInTransit || isDispatched;

                let canArrive = false;
                if (canOperateStops && isPending && !foundNextPending) {
                    canArrive = true;
                    foundNextPending = true;
                }

                let canRecordDrop = isInTransit && isArrived;
                let canMarkDelivered = isInTransit && isArrived && (s.records && s.records.length > 0);
                let canMarkFailed = canOperateStops && (isPending || isArrived);

                let stopStatusBadge = `<span class="badge bg-secondary font-monospace">${escapeHtml(s.status)}</span>`;
                if (isPending) stopStatusBadge = `<span class="badge bg-primary-subtle text-primary border border-primary-subtle font-monospace"><i class="bi bi-clock me-1"></i>PENDING</span>`;
                else if (isArrived) stopStatusBadge = `<span class="badge bg-warning text-dark font-monospace"><i class="bi bi-geo-alt-fill me-1"></i>ARRIVED</span>`;
                else if (isDelivered) stopStatusBadge = `<span class="badge bg-success font-monospace"><i class="bi bi-check2-circle me-1"></i>DELIVERED</span>`;
                else if (isFailed) stopStatusBadge = `<span class="badge bg-danger font-monospace"><i class="bi bi-x-circle me-1"></i>FAILED</span>`;

                const allocDetails = (s.allocations || []).map(a =>
                    `Req #${a.requestId}: <strong>${a.allocatedQuantity}</strong> ${a.unit} ${a.supplyItemType}`
                ).join('<br>');

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="text-center fw-bold">${s.stopSequence}</td>
                    <td class="fw-bold font-monospace">#${s.stopId}</td>
                    <td class="fw-semibold">${escapeHtml(s.zoneName || 'Zone #' + s.zoneId)}</td>
                    <td>${stopStatusBadge}</td>
                    <td class="small text-muted">${formatTimestamp(s.actualArrivalTime)}</td>
                    <td class="small">${allocDetails || '-'}</td>
                    <td class="text-center">
                        <div class="btn-group btn-group-sm">
                            <button type="button" class="btn btn-outline-primary btn-stop-arrive" data-id="${s.stopId}" ${canArrive ? '' : 'disabled'} title="Mark arrived">
                                Arrive
                            </button>
                            <button type="button" class="btn btn-outline-success btn-stop-record-drop" data-id="${s.stopId}" ${canRecordDrop ? '' : 'disabled'} title="Record relief drop">
                                Drop
                            </button>
                            <button type="button" class="btn btn-outline-success btn-stop-mark-delivered" data-id="${s.stopId}" ${canMarkDelivered ? '' : 'disabled'} title="Mark delivered">
                                Done
                            </button>
                            <button type="button" class="btn btn-outline-danger btn-stop-mark-failed" data-id="${s.stopId}" ${canMarkFailed ? '' : 'disabled'} title="Mark failed">
                                Fail
                            </button>
                        </div>
                    </td>
                `;
                stopsTbody.appendChild(tr);
            });
        }

        // Bind Stop Action Buttons
        stopsTbody.querySelectorAll(".btn-stop-arrive").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const stopId = Number(e.currentTarget.getAttribute("data-id"));
                stopArrive(stopId);
            });
        });

        stopsTbody.querySelectorAll(".btn-stop-record-drop").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const stopId = Number(e.currentTarget.getAttribute("data-id"));
                openRecordDeliveryModal(stopId);
            });
        });

        stopsTbody.querySelectorAll(".btn-stop-mark-delivered").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const stopId = Number(e.currentTarget.getAttribute("data-id"));
                stopMarkDelivered(stopId);
            });
        });

        stopsTbody.querySelectorAll(".btn-stop-mark-failed").forEach(btn => {
            btn.addEventListener("click", (e) => {
                const stopId = Number(e.currentTarget.getAttribute("data-id"));
                openStopFailedModal(stopId);
            });
        });

        // Load Mission Deliveries Table
        const delivRes = await fetch(`/api/supply-operations/missions/${missionId}/deliveries`);
        const delivs = delivRes.ok ? await delivRes.json() : [];

        delivTbody.innerHTML = "";
        if (delivs.length === 0) {
            delivTbody.innerHTML = `<tr><td colspan="10" class="text-center py-2 text-muted">No relief drops recorded yet.</td></tr>`;
        } else {
            delivs.forEach(d => {
                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${d.deliveryRecordId}</td>
                    <td class="font-monospace">Stop #${d.stopId}</td>
                    <td class="fw-bold font-monospace text-primary">#${d.requestId}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(d.supplyItemType)}</span></td>
                    <td>${d.plannedQuantity}</td>
                    <td class="fw-bold text-success">${d.actualDeliveredQuantity}</td>
                    <td>${d.fullyDelivered ? '<span class="badge bg-success">FULL</span>' : '<span class="badge bg-warning text-dark">PARTIAL</span>'}</td>
                    <td class="small">${escapeHtml(d.recordedBy || '-')}</td>
                    <td class="small text-muted">${formatTimestamp(d.deliveryTimestamp)}</td>
                    <td class="small text-muted">${escapeHtml(d.notes || '-')}</td>
                `;
                delivTbody.appendChild(tr);
            });
        }

    } catch (err) {
        stopsTbody.innerHTML = `<tr><td colspan="7" class="text-danger small py-2">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function missionStart() {
    if (!currentCommandMissionId) return;

    try {
        const res = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/start`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ officerName: "LOGISTICS_OPERATOR" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        showSuppliesAlert(`Mission #${currentCommandMissionId} is now IN_TRANSIT! Fleet en route.`);
        await loadActiveMissions();
        commandMission(currentCommandMissionId);
    } catch (err) {
        alert(`Failed to start mission: ${err.message}`);
    }
}

async function stopArrive(stopId) {
    if (!currentCommandMissionId) return;

    try {
        const res = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/stops/${stopId}/arrive`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ officerName: "LOGISTICS_OPERATOR" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        commandMission(currentCommandMissionId);
    } catch (err) {
        alert(`Arrival recording failed: ${err.message}`);
    }
}

async function openRecordDeliveryModal(stopId) {
    if (!currentCommandMissionId) return;

    document.getElementById("rec-delivery-mission-id").value = currentCommandMissionId;
    document.getElementById("rec-delivery-stop-id").value = stopId;
    const reqSelect = document.getElementById("rec-delivery-request-select");
    const plannedInput = document.getElementById("rec-delivery-planned-qty");
    const actualInput = document.getElementById("rec-delivery-actual-qty");
    const errBox = document.getElementById("rec-delivery-error-feedback");

    if (errBox) errBox.classList.add("d-none");
    reqSelect.innerHTML = `<option value="">-- Choose Allocation --</option>`;
    plannedInput.value = "";
    actualInput.value = "";

    try {
        // Fetch Stop allocations
        const stopRes = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/stops/${stopId}`);
        if (!stopRes.ok) throw new Error("Could not retrieve stop allocations");
        const stop = await stopRes.json();

        // Fetch already recorded deliveries to enforce Single-Drop Architecture
        const delivRes = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/stops/${stopId}/deliveries`);
        const delivs = delivRes.ok ? await delivRes.json() : [];
        const recordedReqIds = new Set(delivs.map(d => d.requestId));

        let availableAllocCount = 0;
        (stop.allocations || []).forEach(a => {
            if (!recordedReqIds.has(a.requestId)) {
                availableAllocCount++;
                const opt = document.createElement("option");
                opt.value = a.requestId;
                opt.textContent = `Request #${a.requestId} - ${a.allocatedQuantity} ${a.unit} of ${a.supplyItemType}`;
                opt.dataset.planned = a.allocatedQuantity;
                opt.dataset.unit = a.unit;
                opt.dataset.type = a.supplyItemType;
                reqSelect.appendChild(opt);
            }
        });

        if (availableAllocCount === 0) {
            alert("All allocations for this stop have already been recorded! Single-drop enforcement prevents duplicate recordings.");
            return;
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-record-delivery"));
        modal.show();
    } catch (err) {
        alert(`Error opening delivery form: ${err.message}`);
    }
}

async function submitRecordDelivery(e) {
    e.preventDefault();
    const missionId = document.getElementById("rec-delivery-mission-id").value;
    const stopId = document.getElementById("rec-delivery-stop-id").value;
    const reqSelect = document.getElementById("rec-delivery-request-select");
    const opt = reqSelect.selectedOptions[0];
    const actualDeliveredQuantity = parseFloat(document.getElementById("rec-delivery-actual-qty").value);
    const recordedBy = document.getElementById("rec-delivery-operator").value || "LOGISTICS_OPERATOR";
    const notes = document.getElementById("rec-delivery-notes").value;
    const errBox = document.getElementById("rec-delivery-error-feedback");
    const btnSubmit = document.getElementById("btn-submit-record-delivery");

    if (!opt || !opt.value) {
        if (errBox) { errBox.textContent = "Please select a target request allocation."; errBox.classList.remove("d-none"); }
        return;
    }

    const requestId = Number(opt.value);
    const supplyItemType = opt.dataset.type;
    const plannedQty = parseFloat(opt.dataset.planned);

    if (isNaN(actualDeliveredQuantity) || actualDeliveredQuantity <= 0) {
        if (errBox) { errBox.textContent = "Delivered quantity must be greater than zero."; errBox.classList.remove("d-none"); }
        return;
    }

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Recording...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch(`/api/supply-operations/missions/${missionId}/stops/${stopId}/deliveries`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ requestId, supplyItemType, actualDeliveredQuantity, recordedBy, notes })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const record = await res.json();
        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-record-delivery"));
        modal.hide();

        showSuppliesAlert(`Relief drop confirmed! Delivered ${record.actualDeliveredQuantity} ${record.supplyItemType} for Request #${record.requestId}.`);

        await loadDepotsAndStock();
        await loadEligibleDemands();
        commandMission(missionId);
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Record delivery failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-check2-circle me-1"></i>Confirm Delivery Drop`;
    }
}

async function stopMarkDelivered(stopId) {
    if (!currentCommandMissionId) return;

    try {
        const res = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/stops/${stopId}/mark-delivered`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ officerName: "LOGISTICS_OFFICER" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        commandMission(currentCommandMissionId);
    } catch (err) {
        alert(`Failed to mark stop delivered: ${err.message}`);
    }
}

function openStopFailedModal(stopId) {
    document.getElementById("stop-action-mission-id").value = currentCommandMissionId;
    document.getElementById("stop-action-stop-id").value = stopId;
    document.getElementById("stop-action-reason").value = "";
    const errBox = document.getElementById("stop-action-error-feedback");
    if (errBox) errBox.classList.add("d-none");

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-stop-action"));
    modal.show();
}

async function submitStopFailed(e) {
    e.preventDefault();
    const missionId = document.getElementById("stop-action-mission-id").value;
    const stopId = document.getElementById("stop-action-stop-id").value;
    const reason = document.getElementById("stop-action-reason").value.trim();
    const officerName = document.getElementById("stop-action-officer").value || "LOGISTICS_OFFICER";
    const errBox = document.getElementById("stop-action-error-feedback");
    const btnSubmit = document.getElementById("btn-submit-stop-action");

    if (!reason) {
        if (errBox) { errBox.textContent = "Failure reason is strictly mandatory."; errBox.classList.remove("d-none"); }
        return;
    }

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Submitting...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch(`/api/supply-operations/missions/${missionId}/stops/${stopId}/mark-failed`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ reason, officerName })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-stop-action"));
        modal.hide();

        showSuppliesAlert(`Stop #${stopId} under Mission #${missionId} marked FAILED. Unfulfilled stock reservations released and demand re-queued for planning.`, "warning");
        await loadActiveMissions();
        if (typeof commandMission === "function") commandMission(missionId);
        await loadEligibleDemands();
        await loadDepotsAndStock();
        await loadDeliveryAuditLog();
        if (typeof loadPriorityQueue === "function") await loadPriorityQueue();
        if (window.OperationsMapComponent && typeof window.OperationsMapComponent.loadData === "function") {
            window.OperationsMapComponent.loadData();
        }
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Operation failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-x-circle me-1"></i>Confirm Stop Failure`;
    }
}

async function missionComplete() {
    if (!currentCommandMissionId) return;

    if (!confirm(`Confirm completion of Field Delivery Mission #${currentCommandMissionId}?`)) return;

    try {
        const res = await fetch(`/api/supply-operations/missions/${currentCommandMissionId}/complete`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ officerName: "LOGISTICS_OFFICER" })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        showSuppliesAlert(`Mission #${currentCommandMissionId} successfully marked COMPLETED! All field delivery milestones resolved.`);
        await loadActiveMissions();
        await loadDeliveryAuditLog();
        commandMission(currentCommandMissionId);
    } catch (err) {
        alert(`Mission completion failed: ${err.message}`);
    }
}

function openCancelMissionModal() {
    document.getElementById("cancel-mission-id").value = currentCommandMissionId;
    document.getElementById("cancel-mission-reason").value = "";
    const errBox = document.getElementById("cancel-mission-error-feedback");
    if (errBox) errBox.classList.add("d-none");

    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-cancel-mission"));
    modal.show();
}

async function submitCancelMission(e) {
    e.preventDefault();
    const missionId = document.getElementById("cancel-mission-id").value;
    const reason = document.getElementById("cancel-mission-reason").value.trim();
    const officerName = document.getElementById("cancel-mission-officer").value || "LOGISTICS_OFFICER";
    const btnSubmit = document.getElementById("btn-submit-cancel-mission");
    const errBox = document.getElementById("cancel-mission-error-feedback");

    if (!reason) {
        if (errBox) { errBox.textContent = "Cancellation reason is strictly mandatory."; errBox.classList.remove("d-none"); }
        return;
    }

    btnSubmit.disabled = true;
    btnSubmit.innerHTML = `<span class="spinner-border spinner-border-sm me-1"></span>Cancelling...`;
    if (errBox) errBox.classList.add("d-none");

    try {
        const res = await fetch(`/api/supply-operations/missions/${missionId}/cancel`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ reason, officerName })
        });

        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.message || `HTTP ${res.status}`);
        }

        const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById("modal-cancel-mission"));
        modal.hide();

        showSuppliesAlert(`Delivery Mission #${missionId} has been CANCELLED. Reserved warehouse inventory released.`, "danger");
        await loadActiveMissions();
        await loadDepotsAndStock();
        await loadFleetVehicles();
        commandMission(missionId);
    } catch (err) {
        if (errBox) {
            errBox.textContent = `Cancellation failed: ${err.message}`;
            errBox.classList.remove("d-none");
        }
    } finally {
        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `<i class="bi bi-slash-circle me-1"></i>Confirm Mission Cancellation`;
    }
}

/**
 * 6. DELIVERY AUDIT LOG
 */
async function loadDeliveryAuditLog() {
    const tbody = document.getElementById("audit-records-tbody");
    const planAuditTbody = document.getElementById("plan-audit-records-tbody");

    if (tbody) tbody.innerHTML = `<tr><td colspan="11" class="text-center py-3 text-muted"><span class="spinner-border spinner-border-sm me-1"></span>Aggregating authoritative delivery audit records...</td></tr>`;
    if (planAuditTbody) planAuditTbody.innerHTML = `<tr><td colspan="8" class="text-center py-3 text-muted"><span class="spinner-border spinner-border-sm me-1"></span>Loading plan rejection audit records...</td></tr>`;

    let planAudits = [];
    try {
        const planAuditRes = await fetch("/api/supply-operations/audit-logs");
        if (planAuditRes.ok) {
            planAudits = await planAuditRes.json();
            if (!Array.isArray(planAudits)) planAudits = [];
        }
    } catch (e) {
        console.warn("Could not fetch plan audit logs:", e);
    }

    // 1. Render Plan Rejection & Replacement Audits (and Stop Failure Audits)
    if (planAuditTbody) {
        planAuditTbody.innerHTML = "";
        if (planAudits.length === 0) {
            planAuditTbody.innerHTML = `<tr><td colspan="8" class="text-center py-3 text-muted">No plan rejection audit records yet.</td></tr>`;
        } else {
            planAudits.forEach(pa => {
                const tr = document.createElement("tr");
                const isStopFailed = pa.action === "DELIVERY_STOP_FAILED";
                const oldPlanBadge = pa.oldPlanId ? `<span class="badge bg-secondary font-monospace">Plan #${escapeHtml(pa.oldPlanId)}</span>` : `-`;
                const newPlanBadge = pa.newPlanId 
                    ? `<span class="badge bg-primary font-monospace">Plan #${escapeHtml(pa.newPlanId)}</span>` 
                    : `<span class="badge bg-light text-muted border font-monospace">${isStopFailed ? 'N/A (Failed Stop)' : '-'}</span>`;
                const actionBadge = isStopFailed
                    ? `<span class="badge bg-danger"><i class="bi bi-x-circle me-1"></i>${escapeHtml(pa.action)}</span>`
                    : `<span class="badge bg-danger">${escapeHtml(pa.action)}</span>`;

                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${escapeHtml(pa.auditId)}</td>
                    <td>${oldPlanBadge}</td>
                    <td>${newPlanBadge}</td>
                    <td>${actionBadge}</td>
                    <td class="fw-semibold text-danger">${escapeHtml(pa.reason || '-')}</td>
                    <td class="small font-monospace">${escapeHtml(pa.actor || '-')}</td>
                    <td class="small text-muted">${formatTimestamp(pa.timestamp)}</td>
                    <td class="small text-muted">${escapeHtml(pa.details || '-')}</td>
                `;
                planAuditTbody.appendChild(tr);
            });
        }
    }

    // 2. Fetch Mission Delivery Drops and merge with Failed Stop Audits
    if (!tbody) return;
    try {
        // Query missions to gather all drops
        const missionsRes = await fetch("/api/supply-operations/missions");
        if (!missionsRes.ok) throw new Error("Failed to query missions for audit");
        const missions = await missionsRes.json();

        let allRecords = [];
        for (const m of (Array.isArray(missions) ? missions : [])) {
            try {
                const delivRes = await fetch(`/api/supply-operations/missions/${m.missionId}/deliveries`);
                if (delivRes.ok) {
                    const records = await delivRes.json();
                    if (Array.isArray(records)) {
                        allRecords.push(...records);
                    }
                }
            } catch (e) {
                // Non-blocking
            }
        }

        // Merge failed delivery attempts from planAudits into allRecords
        for (const pa of planAudits) {
            if (pa.action === "DELIVERY_STOP_FAILED") {
                const detailsStr = pa.details || "";
                const missionMatch = detailsStr.match(/Mission #(\d+)/);
                const stopMatch = detailsStr.match(/Stop #(\d+)/);
                const reqMatch = detailsStr.match(/Request\(s\): \[?([\d,\s]+)\]?/);
                const plannedMatch = detailsStr.match(/Planned: ([\d.]+)/);
                const deliveredMatch = detailsStr.match(/Delivered: ([\d.]+)/);
                const undeliveredMatch = detailsStr.match(/Undelivered: ([\d.]+)/);
                const stockMatch = detailsStr.match(/Stock Released: (.*?)\. Reason:/);

                allRecords.push({
                    isFailureEvent: true,
                    auditId: pa.auditId,
                    deliveryRecordId: `FAIL-${pa.auditId}`,
                    missionId: missionMatch ? missionMatch[1] : (pa.oldPlanId || "-"),
                    stopId: stopMatch ? stopMatch[1] : "-",
                    requestId: reqMatch ? reqMatch[1] : "-",
                    supplyItemType: stockMatch && stockMatch[1] !== "0.0" ? stockMatch[1] : "UNDELIVERED_STOCK",
                    plannedQuantity: plannedMatch ? plannedMatch[1] : "-",
                    actualDeliveredQuantity: deliveredMatch ? deliveredMatch[1] : "0.0",
                    undeliveredQuantity: undeliveredMatch ? undeliveredMatch[1] : "-",
                    fullyDelivered: false,
                    deliveryTimestamp: pa.timestamp,
                    recordedBy: pa.actor || "LOGISTICS_OFFICER",
                    notes: `FAILED: ${pa.reason || ''} (${detailsStr})`
                });
            }
        }

        tbody.innerHTML = "";
        if (allRecords.length === 0) {
            tbody.innerHTML = `<tr><td colspan="11" class="text-center py-3 text-muted">No delivery drops or failure events have been recorded yet.</td></tr>`;
            return;
        }

        // Sort descending by deliveryTimestamp
        allRecords.sort((a, b) => {
            const timeA = new Date(a.deliveryTimestamp || 0).getTime();
            const timeB = new Date(b.deliveryTimestamp || 0).getTime();
            if (timeA !== timeB) return timeB - timeA;
            return String(b.deliveryRecordId || "").localeCompare(String(a.deliveryRecordId || ""));
        });

        allRecords.forEach(r => {
            const tr = document.createElement("tr");

            if (r.isFailureEvent) {
                tr.className = "table-danger-subtle";
                tr.innerHTML = `
                    <td class="fw-bold font-monospace text-danger">#${escapeHtml(r.deliveryRecordId)}</td>
                    <td class="font-monospace">Mission #${escapeHtml(r.missionId)}</td>
                    <td class="font-monospace text-danger fw-semibold">Stop #${escapeHtml(r.stopId)}</td>
                    <td class="fw-bold font-monospace text-primary">Request #${escapeHtml(r.requestId)}</td>
                    <td><span class="badge bg-danger-subtle text-danger border border-danger">${escapeHtml(r.supplyItemType)}</span></td>
                    <td>${escapeHtml(r.plannedQuantity)}</td>
                    <td class="fw-bold text-danger">${escapeHtml(r.actualDeliveredQuantity)}</td>
                    <td><span class="badge bg-danger"><i class="bi bi-x-circle me-1"></i>FAILED STOP</span></td>
                    <td class="small text-muted">${formatTimestamp(r.deliveryTimestamp)}</td>
                    <td class="small font-monospace">${escapeHtml(r.recordedBy || '-')}</td>
                    <td class="small text-danger">${escapeHtml(r.notes || '-')}</td>
                `;
            } else {
                const fulfillmentBadge = r.fullyDelivered
                    ? `<span class="badge bg-success">FULL</span>`
                    : `<span class="badge bg-warning text-dark">PARTIAL (${r.undeliveredQuantity} remaining)</span>`;

                tr.innerHTML = `
                    <td class="fw-bold font-monospace">#${escapeHtml(r.deliveryRecordId)}</td>
                    <td class="font-monospace">Mission #${escapeHtml(r.missionId)}</td>
                    <td class="font-monospace">Stop #${escapeHtml(r.stopId)}</td>
                    <td class="fw-bold font-monospace text-primary">Request #${escapeHtml(r.requestId)}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(r.supplyItemType)}</span></td>
                    <td>${r.plannedQuantity}</td>
                    <td class="fw-bold text-success">${r.actualDeliveredQuantity}</td>
                    <td>${fulfillmentBadge}</td>
                    <td class="small text-muted">${formatTimestamp(r.deliveryTimestamp)}</td>
                    <td class="small">${escapeHtml(r.recordedBy || '-')}</td>
                    <td class="small text-muted">${escapeHtml(r.notes || '-')}</td>
                `;
            }
            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="11" class="text-danger small py-3"><i class="bi bi-wifi-off me-1"></i>Audit query failed: ${escapeHtml(err.message)}</td></tr>`;
    }
}

/**
 * Utilities
 */
function formatTimestamp(ts) {
    if (!ts) return "-";
    try {
        const dt = new Date(ts);
        if (isNaN(dt.getTime())) return String(ts);
        return dt.toLocaleString([], {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (e) {
        return String(ts);
    }
}

function showSuppliesAlert(msg, type = "success") {
    const container = document.getElementById("supplies-alert-container");
    if (!container) return;

    container.innerHTML = `
        <div class="alert alert-${type} alert-dismissible fade show small shadow-sm" role="alert">
            <i class="bi ${type === 'success' ? 'bi-check-circle-fill' : type === 'warning' ? 'bi-exclamation-triangle-fill' : 'bi-info-circle-fill'} me-2"></i>
            ${escapeHtml(msg)}
            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
        </div>
    `;

    setTimeout(() => {
        const alert = container.querySelector(".alert");
        if (alert) bootstrap.Alert.getOrCreateInstance(alert).close();
    }, 6000);
}

/**
 * Populates the flood zone select dropdown in the Emergency Reporting Form (Person 1)
 */
async function populateZoneDropdown() {
    const zoneSelect = document.getElementById("report-zone-select");
    const zoneError = document.getElementById("zone-select-error");

    if (!zoneSelect) return;

    try {
        const response = await fetch("/api/zones");
        if (!response.ok) {
            throw new Error(`Server returned HTTP ${response.status}`);
        }
        const zones = await response.json();

        zoneSelect.innerHTML = `<option value="">-- Select Affected Flood Zone --</option>`;

        if (zones && zones.length > 0) {
            zones.forEach(zone => {
                const opt = document.createElement("option");
                opt.value = zone.zoneId;
                opt.textContent = `${zone.zoneName} (${zone.riskLevel || 'MEDIUM'})`;
                zoneSelect.appendChild(opt);
            });
        }

        if (zoneError) {
            zoneError.classList.add("d-none");
            zoneError.textContent = "";
        }
    } catch (err) {
        console.warn("Zone dropdown populate error:", err);
        zoneSelect.innerHTML = `<option value="">-- Failed to load zones --</option>`;
        if (zoneError) {
            zoneError.classList.remove("d-none");
            zoneError.textContent = `API request failed: ${err.message || "Could not retrieve zones from server"}`;
        }
    }
}

/**
 * Initializes multi-need selection checkboxes and dynamic subtype panel toggle handlers
 */
function initNeedCheckboxes() {
    const needMappings = [
        { checkboxId: "need-checkbox-medical", panelId: "panel-need-medical" },
        { checkboxId: "need-checkbox-food", panelId: "panel-need-food" },
        { checkboxId: "need-checkbox-water", panelId: "panel-need-water" },
        { checkboxId: "need-checkbox-rescue", panelId: "panel-need-rescue" },
        { checkboxId: "need-checkbox-evacuation", panelId: "panel-need-evacuation" }
    ];

    needMappings.forEach(({ checkboxId, panelId }) => {
        const checkbox = document.getElementById(checkboxId);
        const panel = document.getElementById(panelId);

        if (!checkbox || !panel) return;

        const parentBox = checkbox.closest(".need-select-box");

        // Toggle checkbox when clicking anywhere on the box (except directly on the checkbox itself)
        if (parentBox) {
            parentBox.addEventListener("click", (e) => {
                if (e.target !== checkbox && !e.target.closest("label")) {
                    checkbox.checked = !checkbox.checked;
                    checkbox.dispatchEvent(new Event("change"));
                }
            });
        }

        checkbox.addEventListener("change", () => {
            if (checkbox.checked) {
                panel.classList.remove("d-none");
                if (parentBox) parentBox.classList.add("selected");
            } else {
                panel.classList.add("d-none");
                if (parentBox) parentBox.classList.remove("selected");
                clearSubtypePanelInputs(panelId);
            }

            // Hide the need-selection error message if at least one checkbox is now selected
            const anyChecked = document.querySelectorAll(".need-type-checkbox:checked").length > 0;
            const typeErrorElem = document.getElementById("selected-types-error");
            if (anyChecked && typeErrorElem) {
                typeErrorElem.classList.add("d-none");
            }
        });
    });
}

/**
 * Clears input values within a subtype panel when its need is deselected
 */
function clearSubtypePanelInputs(panelId) {
    switch (panelId) {
        case "panel-need-medical": {
            const crit = document.getElementById("medical-critical-patients");
            const pts = document.getElementById("medical-patients");
            const kits = document.getElementById("medical-kits-required");
            const cond = document.getElementById("medical-condition");
            if (crit) { crit.value = "0"; crit.classList.remove("is-invalid"); }
            if (pts) { pts.value = "0"; pts.classList.remove("is-invalid"); }
            if (kits) { kits.value = "1"; kits.classList.remove("is-invalid"); }
            if (cond) { cond.value = ""; cond.classList.remove("is-invalid"); }
            break;
        }
        case "panel-need-food": {
            const pkts = document.getElementById("food-packets-required");
            const hrs = document.getElementById("food-hours-since-meal");
            const diet = document.getElementById("food-dietary-restrictions");
            if (pkts) { pkts.value = "1"; pkts.classList.remove("is-invalid"); }
            if (hrs) { hrs.value = "0"; hrs.classList.remove("is-invalid"); }
            if (diet) { diet.value = ""; diet.classList.remove("is-invalid"); }
            break;
        }
        case "panel-need-water": {
            const ltr = document.getElementById("water-litres-required");
            if (ltr) { ltr.value = "10.0"; ltr.classList.remove("is-invalid"); }
            break;
        }
        case "panel-need-rescue": {
            const dang = document.getElementById("rescue-people-in-danger");
            const diff = document.getElementById("rescue-access-difficulty");
            const haz = document.getElementById("rescue-hazard-details");
            if (dang) { dang.value = "0"; dang.classList.remove("is-invalid"); }
            if (diff) { diff.value = "UNKNOWN"; diff.classList.remove("is-invalid"); }
            if (haz) { haz.value = ""; haz.classList.remove("is-invalid"); }
            break;
        }
        case "panel-need-evacuation": {
            const child = document.getElementById("evac-children");
            const eld = document.getElementById("evac-elderly");
            const dest = document.getElementById("evac-destination");
            if (child) { child.value = "0"; child.classList.remove("is-invalid"); }
            if (eld) { eld.value = "0"; eld.classList.remove("is-invalid"); }
            if (dest) { dest.value = ""; dest.classList.remove("is-invalid"); }
            break;
        }
    }
}

/**
 * Resets the intake form, removes validation highlights, and hides all subtype panels
 */
function initFormReset() {
    const form = document.getElementById("form-emergency-report");
    if (!form) return;

    form.addEventListener("reset", () => {
        // Allow native form reset to complete, then clear validation and hide panels
        setTimeout(() => {
            clearValidationErrors();

            const panels = document.querySelectorAll("#dynamic-subtype-panels .card");
            panels.forEach(p => p.classList.add("d-none"));

            const boxes = document.querySelectorAll(".need-select-box");
            boxes.forEach(b => b.classList.remove("selected"));

            const subtypePanelIds = [
                "panel-need-medical", "panel-need-food", "panel-need-water",
                "panel-need-rescue", "panel-need-evacuation"
            ];
            subtypePanelIds.forEach(id => clearSubtypePanelInputs(id));
        }, 10);
    });
}

/**
 * Clears form validation error banners and input highlighting
 */
function clearValidationErrors() {
    const alertsElem = document.getElementById("report-form-alerts");
    if (alertsElem) {
        alertsElem.classList.add("d-none");
        alertsElem.innerHTML = "";
    }

    const typeErrorElem = document.getElementById("selected-types-error");
    if (typeErrorElem) {
        typeErrorElem.classList.add("d-none");
    }

    const invalidInputs = document.querySelectorAll("#form-emergency-report .is-invalid");
    invalidInputs.forEach(input => input.classList.remove("is-invalid"));
}

/**
 * Maps backend validation error field paths to form input elements and highlights them
 */
function applyFieldValidationError(fieldPath) {
    const fieldMapping = {
        "zoneId": "report-zone-select",
        "contactName": "report-contact-name",
        "contactPhone": "report-contact-phone",
        "medicalDetails.criticalPatients": "medical-critical-patients",
        "medicalDetails.patients": "medical-patients",
        "medicalDetails.medicalKitsRequired": "medical-kits-required",
        "foodDetails.foodPacketsRequired": "food-packets-required",
        "foodDetails.hoursSinceLastMeal": "food-hours-since-meal",
        "waterDetails.waterLitresRequired": "water-litres-required",
        "rescueDetails.peopleInImmediateDanger": "rescue-people-in-danger",
        "rescueDetails.accessDifficulty": "rescue-access-difficulty",
        "evacuationDetails.children": "evac-children",
        "evacuationDetails.elderly": "evac-elderly"
    };

    if (fieldPath === "selectedTypes") {
        const typeError = document.getElementById("selected-types-error");
        if (typeError) typeError.classList.remove("d-none");
        return;
    }

    // Fix for audit finding: highlight both children and elderly when evacuationDetails cross-field validation fails
    if (fieldPath === "evacuationDetails") {
        const childElem = document.getElementById("evac-children");
        const eldElem = document.getElementById("evac-elderly");
        if (childElem) childElem.classList.add("is-invalid");
        if (eldElem) eldElem.classList.add("is-invalid");
        return;
    }

    const inputId = fieldMapping[fieldPath];
    if (inputId) {
        const elem = document.getElementById(inputId);
        if (elem) elem.classList.add("is-invalid");
    }
}

/**
 * Safely parses fetch HTTP response, handling empty bodies or non-JSON content gracefully
 */
async function safeParseResponse(response) {
    const text = await response.text();
    let data = null;
    if (text && text.trim().length > 0) {
        try {
            data = JSON.parse(text);
        } catch (e) {
            data = { rawBody: text };
        }
    }
    return {
        status: response.status,
        ok: response.ok,
        data: data
    };
}

/**
 * Initializes form submission with atomic POST /api/reports payload construction,
 * client/server validation, in-flight duplicate prevention, and response handling.
 */
function initReportFormSubmission() {
    const form = document.getElementById("form-emergency-report");
    const submitBtn = document.getElementById("btn-submit-report");
    const alertsElem = document.getElementById("report-form-alerts");

    if (!form || !submitBtn) return;

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearValidationErrors();

        // 1. Gather selected request types
        const selectedCheckboxes = document.querySelectorAll(".need-type-checkbox:checked");
        const selectedTypes = Array.from(selectedCheckboxes).map(cb => cb.value);

        // Client-side check: At least one need must be selected
        if (selectedTypes.length === 0) {
            const typeErrorElem = document.getElementById("selected-types-error");
            if (typeErrorElem) typeErrorElem.classList.remove("d-none");

            if (alertsElem) {
                alertsElem.innerHTML = `<strong><i class="bi bi-exclamation-octagon-fill me-1"></i>Validation Error:</strong> Please select at least one emergency need (Medical, Food, Water, Rescue, or Evacuation).`;
                alertsElem.className = "alert alert-danger small mb-3";
                alertsElem.classList.remove("d-none");
                alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
            }
            return;
        }

        // 2. Gather general fields
        const zoneSelect = document.getElementById("report-zone-select");
        const zoneIdVal = zoneSelect ? parseInt(zoneSelect.value, 10) : NaN;
        const immediateDangerVal = Boolean(document.getElementById("report-immediate-danger")?.checked);
        const descriptionVal = document.getElementById("report-description")?.value.trim() || null;
        const contactNameVal = document.getElementById("report-contact-name")?.value.trim() || null;
        const contactPhoneVal = document.getElementById("report-contact-phone")?.value.trim() || null;

        // Client-side check: Zone is selected
        if (isNaN(zoneIdVal)) {
            if (zoneSelect) zoneSelect.classList.add("is-invalid");
            if (alertsElem) {
                alertsElem.innerHTML = `<strong><i class="bi bi-exclamation-octagon-fill me-1"></i>Validation Error:</strong> Please select an affected flood zone.`;
                alertsElem.className = "alert alert-danger small mb-3";
                alertsElem.classList.remove("d-none");
                alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
            }
            return;
        }

        // 3. Construct payload adhering strictly to EmergencyReportDTO
        const reportPayload = {
            zoneId: zoneIdVal,
            immediateDanger: immediateDangerVal,
            description: descriptionVal,
            contactName: contactNameVal,
            contactPhone: contactPhoneVal,
            selectedTypes: selectedTypes
        };

        // Attach subtype DTOs strictly for selected needs only (Rule 5 compliance)
        if (selectedTypes.includes("MEDICAL")) {
            const crit = parseInt(document.getElementById("medical-critical-patients")?.value, 10);
            const pts = parseInt(document.getElementById("medical-patients")?.value, 10);
            const kits = parseInt(document.getElementById("medical-kits-required")?.value, 10);
            const cond = document.getElementById("medical-condition")?.value.trim() || null;
            reportPayload.medicalDetails = {
                criticalPatients: isNaN(crit) ? 0 : crit,
                patients: isNaN(pts) ? 0 : pts,
                medicalKitsRequired: isNaN(kits) ? 0 : kits,
                medicalCondition: cond
            };
        }

        if (selectedTypes.includes("FOOD")) {
            const pkts = parseInt(document.getElementById("food-packets-required")?.value, 10);
            const hrs = parseInt(document.getElementById("food-hours-since-meal")?.value, 10);
            const diet = document.getElementById("food-dietary-restrictions")?.value.trim() || null;
            reportPayload.foodDetails = {
                foodPacketsRequired: isNaN(pkts) ? 1 : pkts,
                hoursSinceLastMeal: isNaN(hrs) ? 0 : hrs,
                dietaryRestrictions: diet
            };
        }

        if (selectedTypes.includes("WATER")) {
            const litres = parseFloat(document.getElementById("water-litres-required")?.value);
            reportPayload.waterDetails = {
                waterLitresRequired: isNaN(litres) ? 0.0 : litres
            };
        }

        if (selectedTypes.includes("RESCUE")) {
            const dang = parseInt(document.getElementById("rescue-people-in-danger")?.value, 10);
            const diff = document.getElementById("rescue-access-difficulty")?.value || "UNKNOWN";
            const haz = document.getElementById("rescue-hazard-details")?.value.trim() || null;
            reportPayload.rescueDetails = {
                peopleInImmediateDanger: isNaN(dang) ? 0 : dang,
                accessDifficulty: diff,
                hazardDetails: haz
            };
        }

        if (selectedTypes.includes("EVACUATION")) {
            const child = parseInt(document.getElementById("evac-children")?.value, 10);
            const eld = parseInt(document.getElementById("evac-elderly")?.value, 10);
            const dest = document.getElementById("evac-destination")?.value.trim() || null;
            reportPayload.evacuationDetails = {
                children: isNaN(child) ? 0 : child,
                elderly: isNaN(eld) ? 0 : eld,
                preferredDestination: dest
            };
        }

        // 4. Duplicate submission prevention
        submitBtn.disabled = true;
        const originalBtnHtml = submitBtn.innerHTML;
        submitBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span> Submitting Report...`;

        try {
            const response = await fetch("/api/reports", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify(reportPayload)
            });

            const parsed = await safeParseResponse(response);

            if (parsed.status === 201 && parsed.data) {
                // Success: Display structured result card
                const formCard = document.getElementById("card-reporting-form");
                const resultCard = document.getElementById("card-report-result");

                if (formCard) formCard.classList.add("d-none");
                if (resultCard) resultCard.classList.remove("d-none");

                // Populate result details
                const corrIdElem = document.getElementById("result-correlation-id");
                const zoneNameElem = document.getElementById("result-zone-name");
                const zoneIdElem = document.getElementById("result-zone-id");
                const totalReqElem = document.getElementById("result-total-requests");

                if (corrIdElem) corrIdElem.textContent = parsed.data.correlationId || "-";
                if (zoneNameElem) zoneNameElem.textContent = parsed.data.zoneName || `Zone #${parsed.data.zoneId}`;
                if (zoneIdElem) zoneIdElem.textContent = `Zone ID: #${parsed.data.zoneId}`;
                if (totalReqElem) totalReqElem.textContent = parsed.data.totalRequestsCreated || "0";

                // Populate created requests table
                renderCreatedRequestsTable(parsed.data.createdRequests);

                // Configure automated ML assessment button
                const assessBtn = document.getElementById("btn-run-batch-assess");
                const feedbackElem = document.getElementById("batch-assess-feedback");
                if (feedbackElem) {
                    feedbackElem.classList.add("d-none");
                    feedbackElem.innerHTML = "";
                }

                if (assessBtn) {
                    // Replace button clone to clean any previous event listeners
                    const freshAssessBtn = assessBtn.cloneNode(true);
                    assessBtn.parentNode.replaceChild(freshAssessBtn, assessBtn);
                    freshAssessBtn.addEventListener("click", () => {
                        runBatchAssessment(parsed.data.correlationId);
                    });
                }

                // Refresh queues, explorer, and dashboard to reflect newly created requests
                loadDashboardOverview();
                loadPriorityQueue();
                loadReviewQueue();
                loadRequestsExplorer();

                resultCard.scrollIntoView({ behavior: "smooth", block: "start" });
            } else if (parsed.status === 400) {
                // Structured validation error
                const errorData = parsed.data || {};
                let errorHtml = `<strong><i class="bi bi-exclamation-octagon-fill me-1"></i>${escapeHtml(errorData.message || "Validation failed for report submission.")}</strong>`;

                const fieldErrors = errorData.fieldErrors || {};
                const keys = Object.keys(fieldErrors);
                if (keys.length > 0) {
                    errorHtml += `<ul class="mb-0 mt-2 ps-3">`;
                    keys.forEach(k => {
                        errorHtml += `<li><strong>${escapeHtml(k)}:</strong> ${escapeHtml(fieldErrors[k])}</li>`;
                        applyFieldValidationError(k);
                    });
                    errorHtml += `</ul>`;
                }

                if (alertsElem) {
                    alertsElem.innerHTML = errorHtml;
                    alertsElem.className = "alert alert-danger small mb-3";
                    alertsElem.classList.remove("d-none");
                    alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
                }
            } else if (parsed.status === 404) {
                // Zone not found or resource missing
                const msg = parsed.data?.message || "The specified flood zone was not found (HTTP 404).";
                if (alertsElem) {
                    alertsElem.innerHTML = `<strong><i class="bi bi-exclamation-triangle-fill me-1"></i>Resource Not Found:</strong> ${escapeHtml(msg)}`;
                    alertsElem.className = "alert alert-warning small mb-3";
                    alertsElem.classList.remove("d-none");
                    alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
                }
            } else {
                // Other unexpected HTTP error
                const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
                if (alertsElem) {
                    alertsElem.innerHTML = `<strong><i class="bi bi-exclamation-triangle-fill me-1"></i>Submission Failed:</strong> ${escapeHtml(errorMsg)}`;
                    alertsElem.className = "alert alert-danger small mb-3";
                    alertsElem.classList.remove("d-none");
                    alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
                }
            }
        } catch (err) {
            if (alertsElem) {
                alertsElem.innerHTML = `<strong><i class="bi bi-wifi-off me-1"></i>Network Error:</strong> Unable to communicate with the server. Please check your connection and retry.`;
                alertsElem.className = "alert alert-danger small mb-3";
                alertsElem.classList.remove("d-none");
                alertsElem.scrollIntoView({ behavior: "smooth", block: "nearest" });
            }
        } finally {
            submitBtn.disabled = false;
            submitBtn.innerHTML = originalBtnHtml;
        }
    });
}

/**
 * Renders the list of created requests into the post-submission summary table
 */
function renderCreatedRequestsTable(requests) {
    const tbody = document.getElementById("result-requests-tbody");
    if (!tbody) return;

    tbody.innerHTML = "";
    if (!requests || requests.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-3">No individual requests created.</td></tr>`;
        return;
    }

    requests.forEach(req => {
        const row = document.createElement("tr");
        row.id = `created-req-row-${req.requestId}`;

        const statusBadge = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;
        const severityBadge = req.severity
            ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
            : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;

        row.innerHTML = `
            <td class="font-monospace fw-bold">#${escapeHtml(req.requestId)}</td>
            <td><span class="fw-semibold text-dark">${escapeHtml(req.requestTypeLabel || req.requestType)}</span></td>
            <td>${escapeHtml(req.peopleAffected)}</td>
            <td class="req-status-cell">${statusBadge}</td>
            <td class="req-severity-cell">${severityBadge}</td>
            <td class="text-muted small">${escapeHtml(req.specificDetails || '-')}</td>
            <td class="text-center">
                <button type="button" class="btn btn-sm btn-outline-info btn-view-request" data-id="${escapeHtml(req.requestId)}" title="View Request Details & Audit History">
                    <i class="bi bi-eye me-1"></i>View
                </button>
            </td>
        `;
        tbody.appendChild(row);
    });
}

/**
 * Triggers batch ML severity assessment for all requests belonging to a correlation ID
 */
async function runBatchAssessment(correlationId) {
    const assessBtn = document.getElementById("btn-run-batch-assess");
    const feedbackElem = document.getElementById("batch-assess-feedback");

    if (!assessBtn || !feedbackElem || !correlationId) return;

    assessBtn.disabled = true;
    const originalBtnHtml = assessBtn.innerHTML;
    assessBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span> Running Automated ML Assessment...`;
    feedbackElem.classList.add("d-none");
    feedbackElem.innerHTML = "";

    try {
        const response = await fetch(`/api/reports/${encodeURIComponent(correlationId)}/assess`, {
            method: "POST"
        });

        const parsed = await safeParseResponse(response);

        if (parsed.status === 200 && Array.isArray(parsed.data)) {
            // Update table with assessed request states
            updateRequestsTableWithAssessedData(parsed.data);

            const total = parsed.data.length;
            const reviewCount = parsed.data.filter(r => r.reviewRequired).length;
            const queuedCount = parsed.data.filter(r => !r.reviewRequired && r.severity).length;

            if (reviewCount === 0) {
                feedbackElem.innerHTML = `
                    <div class="alert alert-success small mb-0">
                        <i class="bi bi-check-circle-fill me-1"></i>
                        <strong>ML Assessment Complete:</strong> All ${total} emergency request(s) were successfully assessed by ML and queued for dispatch triage.
                    </div>
                `;
            } else if (queuedCount === 0) {
                feedbackElem.innerHTML = `
                    <div class="alert alert-warning small mb-0">
                        <i class="bi bi-exclamation-triangle-fill me-1"></i>
                        <strong>ML Assessment Complete (Review Required):</strong> All ${reviewCount} request(s) require manual operator review because the Python ML prediction service was unreachable or returned an error. 
                        In accordance with the <em>Zero Severity Fabrication</em> directive, no synthetic severity was assigned and requests remain safely unqueued.
                    </div>
                `;
            } else {
                feedbackElem.innerHTML = `
                    <div class="alert alert-warning small mb-0">
                        <i class="bi bi-exclamation-triangle-fill me-1"></i>
                        <strong>Partial ML Assessment:</strong> ${queuedCount} request(s) successfully prioritized in queue; ${reviewCount} request(s) require manual operator review due to ML service failure (Zero Severity Fabrication maintained).
                    </div>
                `;
            }
            feedbackElem.classList.remove("d-none");

            // Refresh priority queue, review list, explorer, and dashboard after assessment
            loadDashboardOverview();
            loadPriorityQueue();
            loadReviewQueue();
            loadRequestsExplorer();
        } else if (parsed.status === 404) {
            feedbackElem.innerHTML = `
                <div class="alert alert-danger small mb-0">
                    <i class="bi bi-exclamation-triangle-fill me-1"></i>
                    Reporting session #${escapeHtml(correlationId)} was not found on the server (HTTP 404).
                </div>
            `;
            feedbackElem.classList.remove("d-none");
        } else {
            const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
            feedbackElem.innerHTML = `
                <div class="alert alert-danger small mb-0">
                    <i class="bi bi-exclamation-triangle-fill me-1"></i>
                    ML Assessment failed: ${escapeHtml(errorMsg)}
                </div>
            `;
            feedbackElem.classList.remove("d-none");
        }
    } catch (err) {
        feedbackElem.innerHTML = `
            <div class="alert alert-danger small mb-0">
                <i class="bi bi-wifi-off me-1"></i>
                Network error while calling assessment endpoint: ${escapeHtml(err.message || "Failed to reach server")}
            </div>
        `;
        feedbackElem.classList.remove("d-none");
    } finally {
        assessBtn.disabled = false;
        assessBtn.innerHTML = originalBtnHtml;
    }
}

/**
 * Updates the created requests table with assessed severity and review status
 */
function updateRequestsTableWithAssessedData(assessedList) {
    const tbody = document.getElementById("result-requests-tbody");
    if (!tbody || !assessedList) return;

    tbody.innerHTML = "";
    assessedList.forEach(req => {
        const row = document.createElement("tr");
        row.id = `created-req-row-${req.requestId}`;

        const statusBadge = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;

        let severityHtml = "";
        if (req.severity) {
            severityHtml = `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`;
        } else {
            severityHtml = `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;
        }

        if (req.reviewRequired) {
            severityHtml += ` <span class="badge bg-warning text-dark ms-1" title="ML inference failed. Operator review required."><i class="bi bi-exclamation-triangle-fill me-1"></i>Review Required</span>`;
        }

        row.innerHTML = `
            <td class="font-monospace fw-bold">#${escapeHtml(req.requestId)}</td>
            <td><span class="fw-semibold text-dark">${escapeHtml(req.requestTypeLabel || req.requestType)}</span></td>
            <td>${escapeHtml(req.peopleAffected)}</td>
            <td class="req-status-cell">${statusBadge}</td>
            <td class="req-severity-cell">${severityHtml}</td>
            <td class="text-muted small">${escapeHtml(req.specificDetails || '-')}</td>
            <td class="text-center">
                <button type="button" class="btn btn-sm btn-outline-info btn-view-request" data-id="${escapeHtml(req.requestId)}" title="View Request Details & Audit History">
                    <i class="bi bi-eye me-1"></i>View
                </button>
            </td>
        `;
        tbody.appendChild(row);
    });
}

/**
 * Initializes the "Submit Another Emergency Report" button action
 */
function initAnotherReportButton() {
    const btn = document.getElementById("btn-submit-another");
    if (!btn) return;

    btn.addEventListener("click", () => {
        const formCard = document.getElementById("card-reporting-form");
        const resultCard = document.getElementById("card-report-result");
        const form = document.getElementById("form-emergency-report");

        if (resultCard) resultCard.classList.add("d-none");
        if (formCard) formCard.classList.remove("d-none");
        if (form) form.reset();

        clearValidationErrors();
        formCard.scrollIntoView({ behavior: "smooth", block: "start" });
    });
}

/* ==========================================================================
   Step 3: Operational Priority Queue (Read-Only)
   ========================================================================== */

/**
 * Initializes the Priority Queue UI controls and triggers initial fetch
 */
function initQueueDisplay() {
    const refreshBtn = document.getElementById("btn-refresh-queue");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", () => {
            loadPriorityQueue();
        });
    }

    loadPriorityQueue();
}

/**
 * Loads the operational priority queue in exact deterministic order from GET /api/queue
 */
async function loadPriorityQueue() {
    const loadingElem = document.getElementById("queue-loading");
    const errorElem = document.getElementById("queue-error");
    const emptyElem = document.getElementById("queue-empty");
    const containerElem = document.getElementById("queue-table-container");
    const tbody = document.getElementById("queue-tbody");

    if (!loadingElem || !errorElem || !emptyElem || !containerElem || !tbody) return;

    loadingElem.classList.remove("d-none");
    errorElem.classList.add("d-none");
    emptyElem.classList.add("d-none");
    containerElem.classList.add("d-none");
    tbody.innerHTML = "";

    try {
        const response = await fetch("/api/queue");
        const parsed = await safeParseResponse(response);

        loadingElem.classList.add("d-none");

        if (parsed.status === 200 && Array.isArray(parsed.data)) {
            if (parsed.data.length === 0) {
                emptyElem.classList.remove("d-none");
                return;
            }

            parsed.data.forEach((req, idx) => {
                const row = document.createElement("tr");

                const rankDisplay = `<span class="badge bg-primary rounded-pill font-monospace">#${idx + 1}</span>`;
                const severityBadge = req.severity
                    ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
                    : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;
                const statusBadge = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;
                const dangerBadge = req.immediateDanger
                    ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                    : `<span class="badge bg-light text-muted border">NO</span>`;
                const zoneDisplay = req.zoneName ? `${escapeHtml(req.zoneName)}` : (req.zoneId ? `Zone #${escapeHtml(req.zoneId)}` : '-');

                row.innerHTML = `
                    <td class="text-center">${rankDisplay}</td>
                    <td class="font-monospace fw-bold">#${escapeHtml(req.requestId)}</td>
                    <td><span class="fw-semibold text-dark">${escapeHtml(req.requestTypeLabel || req.requestType)}</span></td>
                    <td>${severityBadge}</td>
                    <td>${statusBadge}</td>
                    <td>${dangerBadge}</td>
                    <td>${escapeHtml(req.peopleAffected)}</td>
                    <td>${escapeHtml(zoneDisplay)}</td>
                    <td class="text-muted small">${escapeHtml(req.specificDetails || '-')}</td>
                    <td class="text-center">
                        <button type="button" class="btn btn-sm btn-outline-info btn-view-request" data-id="${escapeHtml(req.requestId)}" title="View Details & History">
                            <i class="bi bi-eye me-1"></i>View
                        </button>
                    </td>
                `;
                tbody.appendChild(row);
            });

            containerElem.classList.remove("d-none");
        } else {
            const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
            errorElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Failed to load priority queue:</strong> ${escapeHtml(errorMsg)}`;
            errorElem.classList.remove("d-none");
        }
    } catch (err) {
        loadingElem.classList.add("d-none");
        errorElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to connect to the priority queue service.`;
        errorElem.classList.remove("d-none");
    }
}

/* ==========================================================================
   Step 3: Operator Review Queue (Pending Review & Zero Severity Fabrication)
   ========================================================================== */

/**
 * Initializes the Review Queue UI controls and triggers initial fetch
 */
function initReviewQueue() {
    const refreshBtn = document.getElementById("btn-refresh-review");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", () => {
            loadReviewQueue();
        });
    }

    const confirmOverrideBtn = document.getElementById("btn-confirm-override");
    if (confirmOverrideBtn) {
        confirmOverrideBtn.addEventListener("click", () => {
            submitSeverityOverride();
        });
    }

    loadReviewQueue();
}

/**
 * Loads requests requiring operator review from GET /api/requests/review
 */
async function loadReviewQueue() {
    const loadingElem = document.getElementById("review-loading");
    const errorElem = document.getElementById("review-error");
    const emptyElem = document.getElementById("review-empty");
    const containerElem = document.getElementById("review-table-container");
    const tbody = document.getElementById("review-tbody");

    if (!loadingElem || !errorElem || !emptyElem || !containerElem || !tbody) return;

    loadingElem.classList.remove("d-none");
    errorElem.classList.add("d-none");
    emptyElem.classList.add("d-none");
    containerElem.classList.add("d-none");
    tbody.innerHTML = "";

    try {
        const response = await fetch("/api/requests/review");
        const parsed = await safeParseResponse(response);

        loadingElem.classList.add("d-none");

        if (parsed.status === 200 && Array.isArray(parsed.data)) {
            const seenIds = new Set();
            const uniqueRequests = parsed.data.filter(req => {
                if (!req || !req.requestId) return false;
                if (seenIds.has(req.requestId)) return false;
                seenIds.add(req.requestId);
                return true;
            });

            if (uniqueRequests.length === 0) {
                emptyElem.classList.remove("d-none");
                return;
            }

            uniqueRequests.forEach(req => {
                const row = document.createElement("tr");

                const statusBadge = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;
                
                let severityHtml = req.severity
                    ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
                    : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;

                if (req.reviewRequired) {
                    severityHtml += ` <span class="badge bg-warning text-dark ms-1" title="Operator review required"><i class="bi bi-exclamation-triangle-fill me-1"></i>Review Required</span>`;
                }

                const dangerBadge = req.immediateDanger
                    ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                    : `<span class="badge bg-light text-muted border">NO</span>`;
                const zoneDisplay = req.zoneName ? `${escapeHtml(req.zoneName)}` : (req.zoneId ? `Zone #${escapeHtml(req.zoneId)}` : '-');

                row.innerHTML = `
                    <td class="font-monospace fw-bold">#${escapeHtml(req.requestId)}</td>
                    <td><span class="fw-semibold text-dark">${escapeHtml(req.requestTypeLabel || req.requestType)}</span></td>
                    <td>${statusBadge}</td>
                    <td>${severityHtml}</td>
                    <td>${dangerBadge}</td>
                    <td>${escapeHtml(req.peopleAffected)}</td>
                    <td>${escapeHtml(zoneDisplay)}</td>
                    <td class="text-muted small">${escapeHtml(req.specificDetails || '-')}</td>
                    <td class="text-center text-nowrap">
                        <div class="btn-group btn-group-sm" role="group">
                            ${req.severity ? `
                                <button type="button" class="btn btn-outline-success btn-accept-severity" data-id="${escapeHtml(req.requestId)}" title="Accept ML Severity">
                                    <i class="bi bi-check2 me-1"></i>Accept
                                </button>
                                <button type="button" class="btn btn-outline-danger btn-reject-severity" data-id="${escapeHtml(req.requestId)}" data-sev="${escapeHtml(req.severity)}" title="Reject & Assign Severity">
                                    <i class="bi bi-pencil-square me-1"></i>Reject &amp; Assign
                                </button>
                            ` : `
                                <button type="button" class="btn btn-outline-primary btn-assess-single" data-id="${escapeHtml(req.requestId)}" title="Assess Severity with ML">
                                    <i class="bi bi-cpu-fill me-1"></i>Assess
                                </button>
                            `}
                            <button type="button" class="btn btn-outline-info btn-view-request" data-id="${escapeHtml(req.requestId)}" title="View Details & History">
                                <i class="bi bi-eye me-1"></i>View
                            </button>
                        </div>
                    </td>
                `;

                const acceptBtn = row.querySelector(".btn-accept-severity");
                if (acceptBtn) {
                    acceptBtn.addEventListener("click", () => {
                        acceptSeverity(req.requestId, acceptBtn);
                    });
                }

                const rejectBtn = row.querySelector(".btn-reject-severity");
                if (rejectBtn) {
                    rejectBtn.addEventListener("click", () => {
                        openOverrideSeverityModal(req.requestId, req.severity);
                    });
                }

                const assessBtn = row.querySelector(".btn-assess-single");
                if (assessBtn) {
                    assessBtn.addEventListener("click", () => {
                        assessSingleRequest(req.requestId, assessBtn);
                    });
                }

                tbody.appendChild(row);
            });

            containerElem.classList.remove("d-none");
        } else {
            const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
            errorElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Failed to load review queue:</strong> ${escapeHtml(errorMsg)}`;
            errorElem.classList.remove("d-none");
        }
    } catch (err) {
        loadingElem.classList.add("d-none");
        errorElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to connect to review queue endpoint.`;
        errorElem.classList.remove("d-none");
    }
}

/**
 * Triggers individual request severity assessment via POST /api/requests/{id}/assess
 */
async function assessSingleRequest(requestId, btnElem) {
    const alertElem = document.getElementById("review-assess-alert");
    if (!requestId || !btnElem) return;

    btnElem.disabled = true;
    const originalHtml = btnElem.innerHTML;
    btnElem.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span> Assessing...`;

    try {
        const response = await fetch(`/api/requests/${encodeURIComponent(requestId)}/assess`, {
            method: "POST"
        });
        const parsed = await safeParseResponse(response);

        if (parsed.status === 200 && parsed.data) {
            if (parsed.data.reviewRequired) {
                if (alertElem) {
                    alertElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Assessment Attempted:</strong> Request #${escapeHtml(requestId)} could not be automatically assessed by ML (Python service unreachable or returned error). In accordance with <em>Zero Severity Fabrication</em>, severity remains unassigned and the request remains in the review queue.`;
                    alertElem.className = "alert alert-warning small mb-3";
                    alertElem.classList.remove("d-none");
                }
            } else if (parsed.data.severity) {
                if (alertElem) {
                    alertElem.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i><strong>Assessment Succeeded:</strong> Request #${escapeHtml(requestId)} successfully assigned severity <span class="badge badge-severity-${escapeHtml(parsed.data.severity)}">${escapeHtml(parsed.data.severity)}</span> and transitioned to <span class="badge badge-status-${escapeHtml(parsed.data.status)}">${escapeHtml(parsed.data.status)}</span> in the operational priority queue.`;
                    alertElem.className = "alert alert-success small mb-3";
                    alertElem.classList.remove("d-none");
                }
            } else {
                if (alertElem) {
                    alertElem.innerHTML = `<i class="bi bi-info-circle-fill me-1"></i>Request #${escapeHtml(requestId)} was processed.`;
                    alertElem.className = "alert alert-info small mb-3";
                    alertElem.classList.remove("d-none");
                }
            }

            // Refresh review queue, priority queue, explorer, and dashboard to synchronize state
            loadDashboardOverview();
            loadReviewQueue();
            loadPriorityQueue();
            loadRequestsExplorer();
        } else {
            const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
            if (alertElem) {
                alertElem.innerHTML = `<i class="bi bi-exclamation-octagon-fill me-1"></i><strong>Assessment Failed:</strong> ${escapeHtml(errorMsg)}`;
                alertElem.className = "alert alert-danger small mb-3";
                alertElem.classList.remove("d-none");
            }
        }
    } catch (err) {
        if (alertElem) {
            alertElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Failed to communicate with assessment endpoint: ${escapeHtml(err.message || 'Connection failed')}`;
            alertElem.className = "alert alert-danger small mb-3";
            alertElem.classList.remove("d-none");
        }
    } finally {
        if (btnElem) {
            btnElem.disabled = false;
            btnElem.innerHTML = originalHtml;
        }
    }
}

/**
 * Accepts ML predicted severity via POST /api/requests/{id}/accept-severity
 */
async function acceptSeverity(requestId, btnElem) {
    const alertElem = document.getElementById("review-assess-alert");
    if (!requestId) return;

    if (btnElem) {
        btnElem.disabled = true;
        btnElem.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span> Accepting...`;
    }

    try {
        const response = await fetch(`/api/requests/${encodeURIComponent(requestId)}/accept-severity?officerName=Watch%20Officer`, {
            method: "POST"
        });
        const parsed = await safeParseResponse(response);

        if (parsed.status === 200 && parsed.data) {
            if (alertElem) {
                alertElem.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i><strong>Severity Accepted:</strong> Request #${escapeHtml(requestId)} ML severity confirmed as <span class="badge badge-severity-${escapeHtml(parsed.data.severity)}">${escapeHtml(parsed.data.severity)}</span>. Recorded in request history.`;
                alertElem.className = "alert alert-success small mb-3";
                alertElem.classList.remove("d-none");
            }
            loadDashboardOverview();
            loadReviewQueue();
            loadPriorityQueue();
            loadRequestsExplorer();
        } else {
            const errorMsg = parsed.data?.message || parsed.data || `Server returned HTTP ${parsed.status}`;
            if (alertElem) {
                alertElem.innerHTML = `<i class="bi bi-exclamation-octagon-fill me-1"></i><strong>Accept Failed:</strong> ${escapeHtml(errorMsg)}`;
                alertElem.className = "alert alert-danger small mb-3";
                alertElem.classList.remove("d-none");
            }
            if (btnElem) btnElem.disabled = false;
        }
    } catch (err) {
        if (alertElem) {
            alertElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to accept severity.`;
            alertElem.className = "alert alert-danger small mb-3";
            alertElem.classList.remove("d-none");
        }
        if (btnElem) btnElem.disabled = false;
    }
}

/**
 * Opens Officer Severity Override Modal
 */
function openOverrideSeverityModal(requestId, currentSeverity) {
    const modalEl = document.getElementById("modal-override-severity");
    if (!modalEl) return;

    const reqIdInput = document.getElementById("override-request-id");
    if (reqIdInput) reqIdInput.value = requestId;

    const reqIdDisplay = document.getElementById("override-display-req-id");
    if (reqIdDisplay) reqIdDisplay.textContent = `#${requestId}`;
    
    const currSevEl = document.getElementById("override-display-current-sev");
    if (currSevEl) {
        currSevEl.innerHTML = currentSeverity 
            ? `<span class="badge badge-severity-${escapeHtml(currentSeverity)}">${escapeHtml(currentSeverity)}</span>`
            : `<span class="badge bg-secondary">UNASSIGNED</span>`;
    }

    const selectEl = document.getElementById("override-severity-select");
    if (selectEl && currentSeverity) {
        selectEl.value = currentSeverity;
    }

    const reasonInput = document.getElementById("override-reason-input");
    if (reasonInput) reasonInput.value = "";

    const errorEl = document.getElementById("override-reason-error");
    if (errorEl) errorEl.classList.add("d-none");

    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
    modal.show();
}

/**
 * Confirms Officer Severity Override via POST /api/requests/{id}/override-severity
 */
async function submitSeverityOverride() {
    const modalEl = document.getElementById("modal-override-severity");
    const requestId = document.getElementById("override-request-id")?.value;
    const severity = document.getElementById("override-severity-select")?.value;
    const reasonInput = document.getElementById("override-reason-input");
    const reason = reasonInput?.value?.trim() || "";
    const officerName = document.getElementById("override-officer-input")?.value?.trim() || "Watch Officer";
    const errorEl = document.getElementById("override-reason-error");
    const alertElem = document.getElementById("review-assess-alert");
    const confirmBtn = document.getElementById("btn-confirm-override");

    if (!reason) {
        if (errorEl) errorEl.classList.remove("d-none");
        if (reasonInput) reasonInput.focus();
        return;
    }
    if (errorEl) errorEl.classList.add("d-none");

    if (confirmBtn) {
        confirmBtn.disabled = true;
        confirmBtn.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span> Submitting...`;
    }

    try {
        const response = await fetch(`/api/requests/${encodeURIComponent(requestId)}/override-severity`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ severity, reason, officerName })
        });
        const parsed = await safeParseResponse(response);

        if (confirmBtn) {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i>Confirm Override &amp; Reorder Queue`;
        }

        if (parsed.status === 200 && parsed.data) {
            const modal = bootstrap.Modal.getInstance(modalEl);
            if (modal) modal.hide();

            if (alertElem) {
                alertElem.innerHTML = `<i class="bi bi-shield-check me-1"></i><strong>Officer Override Confirmed:</strong> Request #${escapeHtml(requestId)} severity updated to <span class="badge badge-severity-${escapeHtml(parsed.data.severity)}">${escapeHtml(parsed.data.severity)}</span> by ${escapeHtml(officerName)}. Operational priority queue reordered.`;
                alertElem.className = "alert alert-success small mb-3";
                alertElem.classList.remove("d-none");
            }

            loadDashboardOverview();
            loadReviewQueue();
            loadPriorityQueue();
            loadRequestsExplorer();
        } else {
            const errorMsg = parsed.data?.message || parsed.data || `Server returned HTTP ${parsed.status}`;
            if (errorEl) {
                errorEl.textContent = errorMsg;
                errorEl.classList.remove("d-none");
            }
        }
    } catch (err) {
        if (confirmBtn) {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i>Confirm Override &amp; Reorder Queue`;
        }
        if (errorEl) {
            errorEl.textContent = "Network error: Unable to submit severity override.";
            errorEl.classList.remove("d-none");
        }
    }
}

/* ==========================================================================
   Step 3: Emergency Requests Explorer (Filters & Inspection)
   ========================================================================== */

/**
 * Initializes the Request Explorer filter controls and triggers initial fetch
 */
function initRequestExplorer() {
    const applyBtn = document.getElementById("btn-apply-filters");
    const clearBtn = document.getElementById("btn-clear-filters");

    if (applyBtn) {
        applyBtn.addEventListener("click", () => {
            loadRequestsExplorer();
        });
    }

    if (clearBtn) {
        clearBtn.addEventListener("click", () => {
            const statusSelect = document.getElementById("filter-request-status");
            const typeSelect = document.getElementById("filter-request-type");
            const corrInput = document.getElementById("filter-correlation-id");

            if (statusSelect) statusSelect.value = "";
            if (typeSelect) typeSelect.value = "";
            if (corrInput) corrInput.value = "";

            loadRequestsExplorer();
        });
    }

    loadRequestsExplorer();
}

/**
 * Loads requests matching optional filters from GET /api/requests
 */
async function loadRequestsExplorer() {
    const loadingElem = document.getElementById("explorer-loading");
    const errorElem = document.getElementById("explorer-error");
    const emptyElem = document.getElementById("explorer-empty");
    const containerElem = document.getElementById("explorer-table-container");
    const tbody = document.getElementById("explorer-tbody");

    if (!loadingElem || !errorElem || !emptyElem || !containerElem || !tbody) return;

    const statusVal = document.getElementById("filter-request-status")?.value || "";
    const typeVal = document.getElementById("filter-request-type")?.value || "";
    const corrVal = document.getElementById("filter-correlation-id")?.value.trim() || "";

    const params = new URLSearchParams();
    if (statusVal) params.append("status", statusVal);
    if (typeVal) params.append("type", typeVal);
    if (corrVal) params.append("correlationId", corrVal);

    const queryUrl = "/api/requests" + (params.toString() ? "?" + params.toString() : "");

    loadingElem.classList.remove("d-none");
    errorElem.classList.add("d-none");
    emptyElem.classList.add("d-none");
    containerElem.classList.add("d-none");
    tbody.innerHTML = "";

    try {
        const response = await fetch(queryUrl);
        const parsed = await safeParseResponse(response);

        loadingElem.classList.add("d-none");

        if (parsed.status === 200 && Array.isArray(parsed.data)) {
            if (parsed.data.length === 0) {
                emptyElem.classList.remove("d-none");
                return;
            }

            parsed.data.forEach(req => {
                const row = document.createElement("tr");

                const statusBadge = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;
                
                let severityHtml = req.severity
                    ? `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`
                    : `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;

                if (req.reviewRequired) {
                    severityHtml += ` <span class="badge bg-warning text-dark ms-1" title="Review Required"><i class="bi bi-exclamation-triangle-fill me-1"></i>Review</span>`;
                }

                const dangerBadge = req.immediateDanger
                    ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                    : `<span class="badge bg-light text-muted border">NO</span>`;
                const zoneDisplay = req.zoneName ? `${escapeHtml(req.zoneName)}` : (req.zoneId ? `Zone #${escapeHtml(req.zoneId)}` : '-');
                const corrDisplay = req.correlationId ? `<span class="font-monospace text-primary">${escapeHtml(req.correlationId)}</span>` : '-';
                const formattedDate = formatDateTime(req.reportedAt);

                row.innerHTML = `
                    <td class="font-monospace fw-bold">#${escapeHtml(req.requestId)}</td>
                    <td>${corrDisplay}</td>
                    <td><span class="fw-semibold text-dark">${escapeHtml(req.requestTypeLabel || req.requestType)}</span></td>
                    <td>${severityHtml}</td>
                    <td>${statusBadge}</td>
                    <td>${dangerBadge}</td>
                    <td>${escapeHtml(req.peopleAffected)}</td>
                    <td>${escapeHtml(zoneDisplay)}</td>
                    <td class="small text-muted text-nowrap">${escapeHtml(formattedDate)}</td>
                    <td class="text-muted small">${escapeHtml(req.specificDetails || '-')}</td>
                    <td class="text-center">
                        <button type="button" class="btn btn-sm btn-outline-info btn-view-request" data-id="${escapeHtml(req.requestId)}" title="View Details & History">
                            <i class="bi bi-eye me-1"></i>View
                        </button>
                    </td>
                `;
                tbody.appendChild(row);
            });

            containerElem.classList.remove("d-none");
        } else {
            const errorMsg = parsed.data?.message || parsed.data?.error || `Server returned HTTP ${parsed.status}`;
            errorElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Failed to load requests:</strong> ${escapeHtml(errorMsg)}`;
            errorElem.classList.remove("d-none");
        }
    } catch (err) {
        loadingElem.classList.add("d-none");
        errorElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to connect to requests endpoint.`;
        errorElem.classList.remove("d-none");
    }
}

/**
 * Formats ISO date-time string to readable localized representation
 */
function formatDateTime(dtStr) {
    if (!dtStr) return "-";
    try {
        const dt = new Date(dtStr);
        if (isNaN(dt.getTime())) return String(dtStr);
        return dt.toLocaleString([], {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (e) {
        return String(dtStr);
    }
}

function escapeHtml(str) {
    if (!str) return "";
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}

/* ==========================================================================
   Step 4: Request Detail and Audit History Modal
   ========================================================================== */

/**
 * Initializes document-level event delegation for opening the request detail modal.
 * Attaching this once prevents duplicate event listeners and memory leaks across re-renders.
 */
function initRequestDetailModal() {
    document.addEventListener("click", (e) => {
        const btn = e.target.closest(".btn-view-request");
        if (btn) {
            const reqId = btn.getAttribute("data-id") || btn.getAttribute("data-request-id");
            if (reqId) {
                openRequestDetailModal(reqId);
            }
        }
    });
}

// Module-scoped sequence token to prevent race conditions on rapid sequential modal openings
let activeDetailRequestToken = 0;

/**
 * Fetches and displays request details and chronological audit history in the modal.
 * Handles loading, 404 not found, error, and empty history states.
 * Escapes all server text and never displays contact PII.
 */
async function openRequestDetailModal(requestId) {
    if (!requestId) return;

    // Validate request ID as a positive integer before constructing API URLs
    const cleanId = String(requestId).trim();
    if (!/^[1-9]\d*$/.test(cleanId)) {
        console.warn("Invalid request ID for detail modal (expected positive integer):", requestId);
        return;
    }

    const modalElem = document.getElementById("modal-request-detail");
    const loadingElem = document.getElementById("modal-detail-loading");
    const errorElem = document.getElementById("modal-detail-error");
    const contentElem = document.getElementById("modal-detail-content");

    if (!modalElem || !loadingElem || !errorElem || !contentElem) return;

    // Increment request token to invalidate in-flight responses from previous openings
    const requestToken = ++activeDetailRequestToken;

    // Reset previous modal content immediately to prevent stale data display
    loadingElem.classList.remove("d-none");
    errorElem.classList.add("d-none");
    errorElem.innerHTML = "";
    contentElem.classList.add("d-none");

    // Clear detail fields
    const reqIdElem = document.getElementById("modal-field-request-id");
    const corrIdElem = document.getElementById("modal-field-correlation-id");
    const reportedAtElem = document.getElementById("modal-field-reported-at");
    const typeElem = document.getElementById("modal-field-type");
    const statusElem = document.getElementById("modal-field-status");
    const severityElem = document.getElementById("modal-field-severity");
    const dangerElem = document.getElementById("modal-field-danger");
    const peopleElem = document.getElementById("modal-field-people");
    const zoneElem = document.getElementById("modal-field-zone");
    const reviewElem = document.getElementById("modal-field-review");
    const specificDetailsElem = document.getElementById("modal-field-specific-details");
    const descriptionElem = document.getElementById("modal-field-description");
    const historyCountElem = document.getElementById("modal-history-count");
    const historyEmptyElem = document.getElementById("modal-history-empty");
    const historyTableContainer = document.getElementById("modal-history-table-container");
    const historyTbody = document.getElementById("modal-history-tbody");

    if (reqIdElem) reqIdElem.textContent = `#${cleanId}`;
    if (corrIdElem) corrIdElem.textContent = "-";
    if (reportedAtElem) reportedAtElem.textContent = "-";
    if (typeElem) typeElem.textContent = "-";
    if (statusElem) statusElem.innerHTML = "-";
    if (severityElem) severityElem.innerHTML = "-";
    if (dangerElem) dangerElem.innerHTML = "-";
    if (peopleElem) peopleElem.textContent = "-";
    if (zoneElem) zoneElem.textContent = "-";
    if (reviewElem) reviewElem.innerHTML = "-";
    if (specificDetailsElem) specificDetailsElem.textContent = "-";
    if (descriptionElem) descriptionElem.textContent = "-";
    if (historyCountElem) historyCountElem.textContent = "0 events";
    if (historyEmptyElem) {
        historyEmptyElem.classList.add("d-none");
        historyEmptyElem.className = "alert alert-info small d-none mb-0";
        historyEmptyElem.innerHTML = `<i class="bi bi-info-circle-fill me-1"></i>No lifecycle history events recorded for this request.`;
    }
    if (historyTableContainer) historyTableContainer.classList.add("d-none");
    if (historyTbody) historyTbody.innerHTML = "";

    // Show Bootstrap modal
    const modalInstance = bootstrap.Modal.getOrCreateInstance(modalElem);
    modalInstance.show();

    try {
        // Concurrently fetch request details and history independently using Promise.allSettled
        // This ensures transport-level history failures do not block request details from rendering
        const [reqResult, histResult] = await Promise.allSettled([
            fetch(`/api/requests/${encodeURIComponent(cleanId)}`).then(res => safeParseResponse(res)),
            fetch(`/api/requests/${encodeURIComponent(cleanId)}/history`).then(res => safeParseResponse(res))
        ]);

        // Guard against race condition: discard if a newer modal request was triggered
        if (requestToken !== activeDetailRequestToken) {
            return;
        }

        // Handle request details transport failure
        if (reqResult.status === "rejected") {
            loadingElem.classList.add("d-none");
            errorElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to connect to request service: ${escapeHtml(reqResult.reason?.message || "Connection failed")}`;
            errorElem.classList.remove("d-none");
            return;
        }

        const parsedReq = reqResult.value;

        // Handle Request Details Response
        if (parsedReq.status === 404) {
            loadingElem.classList.add("d-none");
            errorElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Request Not Found:</strong> Emergency request #${escapeHtml(cleanId)} was not found on the server (HTTP 404).`;
            errorElem.classList.remove("d-none");
            return;
        }

        if (parsedReq.status !== 200 || !parsedReq.data) {
            const errorMsg = parsedReq.data?.message || parsedReq.data?.error || `Server returned HTTP ${parsedReq.status}`;
            loadingElem.classList.add("d-none");
            errorElem.innerHTML = `<i class="bi bi-exclamation-octagon-fill me-1"></i><strong>API Error:</strong> ${escapeHtml(errorMsg)}`;
            errorElem.classList.remove("d-none");
            return;
        }

        const req = parsedReq.data;

        // Populate Request Core Details (Zero contact/PII exposure)
        if (reqIdElem) reqIdElem.textContent = `#${escapeHtml(req.requestId)}`;
        if (corrIdElem) corrIdElem.textContent = req.correlationId ? escapeHtml(req.correlationId) : "-";
        if (reportedAtElem) reportedAtElem.textContent = formatDateTime(req.reportedAt);
        if (typeElem) typeElem.textContent = escapeHtml(req.requestTypeLabel || req.requestType || "-");

        if (statusElem) {
            statusElem.innerHTML = `<span class="badge badge-status-${req.status || 'NEW'}">${escapeHtml(req.status || 'NEW')}</span>`;
        }

        if (severityElem) {
            if (req.severity) {
                severityElem.innerHTML = `<span class="badge badge-severity-${req.severity}">${escapeHtml(req.severity)}</span>`;
            } else {
                severityElem.innerHTML = `<span class="badge badge-severity-UNASSIGNED">UNASSIGNED</span>`;
            }
        }

        if (dangerElem) {
            dangerElem.innerHTML = req.immediateDanger
                ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>YES</span>`
                : `<span class="badge bg-light text-muted border">NO</span>`;
        }

        if (peopleElem) {
            peopleElem.textContent = String(req.peopleAffected);
        }

        if (zoneElem) {
            const zoneText = req.zoneName
                ? `${req.zoneName} (ID: #${req.zoneId})`
                : (req.zoneId ? `Zone #${req.zoneId}` : "-");
            zoneElem.textContent = zoneText;
        }

        if (reviewElem) {
            if (req.reviewRequired) {
                reviewElem.innerHTML = `<span class="badge bg-warning text-dark"><i class="bi bi-exclamation-triangle-fill me-1"></i>Review Required (ML Unreachable / Low Confidence)</span>`;
            } else {
                reviewElem.innerHTML = `<span class="badge bg-light text-success border"><i class="bi bi-check-circle me-1"></i>Normal Operation (No Review Required)</span>`;
            }
        }

        if (specificDetailsElem) {
            if (req.specificDetails && req.specificDetails.trim()) {
                specificDetailsElem.innerHTML = escapeHtml(req.specificDetails);
            } else {
                specificDetailsElem.innerHTML = `<span class="text-muted fst-italic">No subtype-specific details recorded.</span>`;
            }
        }

        if (descriptionElem) {
            if (req.description && req.description.trim()) {
                descriptionElem.innerHTML = escapeHtml(req.description);
            } else {
                descriptionElem.innerHTML = `<span class="text-muted fst-italic">No additional incident description provided.</span>`;
            }
        }

        // Populate Chronological Audit History with independent error feedback
        if (histResult.status === "rejected") {
            // Transport-level history failure: clear error feedback isolated to history section
            if (historyCountElem) historyCountElem.textContent = "Error";
            if (historyEmptyElem) {
                historyEmptyElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i>Unable to load audit history: ${escapeHtml(histResult.reason?.message || "Transport error")}`;
                historyEmptyElem.className = "alert alert-warning small mb-0";
                historyEmptyElem.classList.remove("d-none");
            }
            if (historyTableContainer) historyTableContainer.classList.add("d-none");
        } else {
            const parsedHist = histResult.value;

            if (parsedHist.status === 200 && Array.isArray(parsedHist.data)) {
                const events = [...parsedHist.data].sort((a, b) => {
                    const tA = new Date(a.eventTimestamp).getTime() || 0;
                    const tB = new Date(b.eventTimestamp).getTime() || 0;
                    return tA - tB;
                });

                if (historyCountElem) {
                    historyCountElem.textContent = `${events.length} event${events.length === 1 ? '' : 's'}`;
                }

                if (events.length === 0) {
                    if (historyEmptyElem) historyEmptyElem.classList.remove("d-none");
                    if (historyTableContainer) historyTableContainer.classList.add("d-none");
                } else {
                    if (historyEmptyElem) historyEmptyElem.classList.add("d-none");
                    if (historyTableContainer) historyTableContainer.classList.remove("d-none");

                    if (historyTbody) {
                        historyTbody.innerHTML = "";
                        events.forEach(evt => {
                            const row = document.createElement("tr");

                            let transitionHtml = "-";
                            if (evt.oldStatus && evt.newStatus) {
                                transitionHtml = `
                                    <span class="badge badge-status-${evt.oldStatus} small">${escapeHtml(evt.oldStatus)}</span>
                                    <i class="bi bi-arrow-right text-muted mx-1"></i>
                                    <span class="badge badge-status-${evt.newStatus} small">${escapeHtml(evt.newStatus)}</span>
                                `;
                            } else if (evt.newStatus) {
                                transitionHtml = `<span class="badge badge-status-${evt.newStatus} small">${escapeHtml(evt.newStatus)}</span>`;
                            }

                            row.innerHTML = `
                                <td class="small text-muted text-nowrap">${escapeHtml(formatDateTime(evt.eventTimestamp))}</td>
                                <td><span class="badge bg-light text-dark border font-monospace history-action-badge">${escapeHtml(evt.action || '-')}</span></td>
                                <td><span class="badge bg-secondary-subtle text-dark border">${escapeHtml(evt.actor || '-')}</span></td>
                                <td class="text-nowrap">${transitionHtml}</td>
                                <td class="small">${escapeHtml(evt.details || '-')}</td>
                            `;
                            historyTbody.appendChild(row);
                        });
                    }
                }
            } else if (parsedHist.status === 404) {
                // No history recorded / empty
                if (historyCountElem) historyCountElem.textContent = "0 events";
                if (historyEmptyElem) historyEmptyElem.classList.remove("d-none");
                if (historyTableContainer) historyTableContainer.classList.add("d-none");
            } else {
                // History endpoint API error
                const histErr = parsedHist.data?.message || `HTTP ${parsedHist.status}`;
                if (historyCountElem) historyCountElem.textContent = "Error";
                if (historyEmptyElem) {
                    historyEmptyElem.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>Unable to load audit history: ${escapeHtml(histErr)}`;
                    historyEmptyElem.className = "alert alert-warning small mb-0";
                    historyEmptyElem.classList.remove("d-none");
                }
                if (historyTableContainer) historyTableContainer.classList.add("d-none");
            }
        }

        // Show populated modal content
        loadingElem.classList.add("d-none");
        contentElem.classList.remove("d-none");
    } catch (err) {
        // Guard against race condition in error handling
        if (requestToken !== activeDetailRequestToken) {
            return;
        }
        loadingElem.classList.add("d-none");
        errorElem.innerHTML = `<i class="bi bi-wifi-off me-1"></i><strong>Network Error:</strong> Unable to connect to the server: ${escapeHtml(err.message || "Connection failed")}`;
        errorElem.classList.remove("d-none");
    }
}

// ==============================================================================
// 10. Operations Map Component (Shared Extensible Waterway Canvas)
// ==============================================================================

window.OperationsMapComponent = {
    svgId: "waterway-operations-svg",
    data: null,
    activeSupplyMissions: [],
    selectedEdgeId: null,
    selectedMissionId: null,
    selectedSupplyMissionId: null,
    selectedNodeId: null,
    layers: new Map(),
    initialized: false,
    autoRefreshInterval: null,

    registerLayer(id, layerConfig) {
        if (!id || !layerConfig || typeof layerConfig.render !== "function") return;
        this.layers.set(id, layerConfig);
        if (this.data) {
            this.render();
        }
    },

    unregisterLayer(id) {
        this.layers.delete(id);
        if (this.data) {
            this.render();
        }
    },

    getLayer(id) {
        return this.layers.get(id);
    },

    init() {
        if (this.initialized) return;
        this.initialized = true;

        const refreshBtn = document.getElementById("btn-refresh-ops-map");
        if (refreshBtn) {
            refreshBtn.addEventListener("click", () => {
                this.loadData();
            });
        }

        const confirmActionBtn = document.getElementById("btn-ops-map-confirm-edge-action");
        if (confirmActionBtn) {
            confirmActionBtn.addEventListener("click", () => {
                this.confirmEdgeAction();
            });
        }

        const closePopupBtn = document.getElementById("btn-close-edge-popup");
        if (closePopupBtn) {
            closePopupBtn.addEventListener("click", () => {
                const popup = document.getElementById("ops-map-edge-popup");
                if (popup) popup.style.display = "none";
            });
        }

        const popupActionBtn = document.getElementById("popup-edge-action-btn");
        if (popupActionBtn) {
            popupActionBtn.addEventListener("click", () => {
                if (this.selectedEdgeId) {
                    this.promptEdgeAction(this.selectedEdgeId);
                }
            });
        }

        // Automatic interval refresh when Operations Map tab is open
        const opsTabBtn = document.getElementById("tab-ops-map");
        if (opsTabBtn) {
            opsTabBtn.addEventListener("shown.bs.tab", () => {
                this.loadData();
                if (!this.autoRefreshInterval) {
                    this.autoRefreshInterval = setInterval(() => {
                        const panel = document.getElementById("panel-ops-map");
                        if (panel && panel.classList.contains("active")) {
                            this.loadData();
                        } else {
                            clearInterval(this.autoRefreshInterval);
                            this.autoRefreshInterval = null;
                        }
                    }, 15000);
                }
            });
        }

        document.querySelectorAll('button[data-bs-toggle="pill"]').forEach(btn => {
            if (btn.id !== "tab-ops-map") {
                btn.addEventListener("shown.bs.tab", () => {
                    if (this.autoRefreshInterval) {
                        clearInterval(this.autoRefreshInterval);
                        this.autoRefreshInterval = null;
                    }
                });
            }
        });
    },

    async loadData() {
        this.init();
        try {
            const [rescueRes, supplyRes] = await Promise.all([
                fetch("/api/rescue-operations/map/data"),
                fetch("/api/supply-operations/missions/active-map").catch(() => null)
            ]);

            if (!rescueRes.ok) throw new Error(`HTTP ${rescueRes.status}`);
            const data = await rescueRes.json();
            this.data = data;

            let supplyMissions = [];
            if (supplyRes && supplyRes.ok) {
                supplyMissions = await supplyRes.json();
            }
            this.activeSupplyMissions = Array.isArray(supplyMissions) ? supplyMissions : [];

            // 1. Update stats
            const statActive = document.getElementById("ops-map-stat-active-missions");
            if (statActive) statActive.textContent = data.totalActiveMissions || 0;

            const statSupply = document.getElementById("ops-map-stat-active-supply-missions");
            if (statSupply) statSupply.textContent = this.activeSupplyMissions.length;

            const statBlocked = document.getElementById("ops-map-stat-blocked-edges");
            if (statBlocked) statBlocked.textContent = data.totalBlockedEdges || 0;

            const statShelters = document.getElementById("ops-map-stat-shelters");
            if (statShelters && Array.isArray(data.nodes)) {
                const openShelters = data.nodes.filter(n => n.type === "SHELTER" && n.status === "OPEN").length;
                statShelters.textContent = openShelters;
            }

            const badgeCount = document.getElementById("ops-map-mission-count-badge");
            if (badgeCount) badgeCount.textContent = `${data.totalActiveMissions || 0} Active`;

            const supplyBadge = document.getElementById("ops-map-supply-mission-count-badge");
            if (supplyBadge) supplyBadge.textContent = `${this.activeSupplyMissions.length} Active`;

            // 2. Check for blocked active missions with revised plan proposals (Requirement 5)
            this.updateAlertBanner();

            // 3. Render mission lists in right panel
            this.renderMissionsList();
            this.renderSupplyMissionsList();

            // 4. Render SVG map canvas
            this.render();

            // 5. Restore or refresh inspector
            if (this.selectedSupplyMissionId) {
                this.selectSupplyMission(this.selectedSupplyMissionId);
            } else if (this.selectedMissionId) {
                this.selectMission(this.selectedMissionId);
            } else if (this.selectedEdgeId) {
                this.selectEdge(this.selectedEdgeId);
            } else if (this.selectedNodeId) {
                this.selectNode(this.selectedNodeId);
            }

        } catch (err) {
            console.error("OperationsMapComponent: Failed to load map data:", err);
        }
    },

    updateAlertBanner() {
        const alertContainer = document.getElementById("ops-map-alert-container");
        if (!alertContainer) return;

        if (!this.data || !Array.isArray(this.data.activeMissions)) {
            alertContainer.style.display = "none";
            alertContainer.innerHTML = "";
            return;
        }

        const blockedMission = this.data.activeMissions.find(m => m.revisedPlanId && (m.status === "BLOCKED" || m.revisedPlanId));

        if (blockedMission) {
            const waypointsStr = Array.isArray(blockedMission.revisedWaypoints)
                ? blockedMission.revisedWaypoints.join(" &rarr; ")
                : "Proposed Alternative";
            const distStr = blockedMission.revisedDistanceKm ? `${blockedMission.revisedDistanceKm.toFixed(1)} km` : "";
            const timeStr = blockedMission.revisedTimeMinutes ? `${blockedMission.revisedTimeMinutes.toFixed(0)} min` : "";
            const metricsStr = (distStr || timeStr) ? `(${distStr}${distStr && timeStr ? ', ' : ''}${timeStr})` : "";

            alertContainer.innerHTML = `
                <div class="alert alert-danger d-flex justify-content-between align-items-center flex-wrap gap-2 shadow-sm border border-danger mb-0">
                    <div>
                        <div class="d-flex align-items-center gap-2 mb-1">
                            <span class="badge bg-danger"><i class="bi bi-exclamation-octagon-fill me-1"></i>WATERWAY CORRIDOR BLOCKED</span>
                            <strong class="text-danger">Active Mission ${escapeHtml(blockedMission.missionId)} (Request #${blockedMission.requestId}) Blocked</strong>
                        </div>
                        <div class="small text-dark">
                            Obstruction encountered on planned route. Alternative waterway path proposed via:
                            <span class="fw-bold font-monospace text-primary">${waypointsStr}</span> ${escapeHtml(metricsStr)}
                            to destination <strong>${escapeHtml(blockedMission.revisedShelterName || 'Designated Shelter')}</strong>.
                        </div>
                    </div>
                    <button class="btn btn-warning fw-bold btn-sm shadow-sm" id="btn-ops-map-approve-revised" data-plan-id="${escapeHtml(blockedMission.revisedPlanId)}">
                        <i class="bi bi-check-circle-fill me-1"></i>Approve Revised Plan
                    </button>
                </div>
            `;
            alertContainer.style.display = "block";

            const btnApprove = document.getElementById("btn-ops-map-approve-revised");
            if (btnApprove) {
                btnApprove.addEventListener("click", () => {
                    this.approveRevisedPlan(blockedMission.revisedPlanId);
                });
            }
        } else {
            alertContainer.style.display = "none";
            alertContainer.innerHTML = "";
        }
    },

    renderMissionsList() {
        const listElem = document.getElementById("ops-map-active-missions-list");
        if (!listElem) return;

        if (!this.data || !Array.isArray(this.data.activeMissions) || this.data.activeMissions.length === 0) {
            listElem.innerHTML = `
                <div class="text-center text-muted py-3 small">
                    <i class="bi bi-info-circle me-1"></i>No active rescue missions currently deployed.
                </div>
            `;
            return;
        }

        listElem.innerHTML = "";
        this.data.activeMissions.forEach(m => {
            const card = document.createElement("div");
            const isSelected = this.selectedMissionId === m.missionId;
            card.className = `p-2 mb-2 rounded border ops-mission-card ${isSelected ? 'active-selected border-primary shadow-sm' : 'bg-white'}`;
            
            const isBlocked = m.status === "BLOCKED" || m.revisedPlanId;
            const statusBadge = isBlocked
                ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>BLOCKED</span>`
                : `<span class="badge bg-success">ACTIVE</span>`;

            const stageLabel = (m.markerPosition && m.markerPosition.stageLabel) ? m.markerPosition.stageLabel : m.stage;

            card.innerHTML = `
                <div class="d-flex justify-content-between align-items-center mb-1">
                    <strong class="small text-dark font-monospace">${escapeHtml(m.missionId)}</strong>
                    <div>${statusBadge}</div>
                </div>
                <div class="small text-muted d-flex justify-content-between mb-1">
                    <span>Req #${m.requestId} &bull; ${escapeHtml(m.boatName || m.boatId)}</span>
                    <span class="badge bg-light text-dark border font-monospace" style="font-size: 10px;">${escapeHtml(stageLabel)}</span>
                </div>
                <div class="small d-flex justify-content-between text-secondary">
                    <span><i class="bi bi-geo-alt me-1"></i>Start: <strong>${escapeHtml(m.startDepot || 'Depot 1')}</strong></span>
                    <span><i class="bi bi-shield-check me-1"></i>Dest: <strong>${escapeHtml(m.destinationShelterName || 'Shelter')}</strong></span>
                </div>
            `;

            card.addEventListener("click", () => {
                this.selectMission(m.missionId);
            });

            listElem.appendChild(card);
        });
    },

    renderSupplyMissionsList() {
        const listElem = document.getElementById("ops-map-active-supply-missions-list");
        if (!listElem) return;

        if (!Array.isArray(this.activeSupplyMissions) || this.activeSupplyMissions.length === 0) {
            listElem.innerHTML = `
                <div class="text-center text-muted py-3 small">
                    <i class="bi bi-info-circle me-1"></i>No active supply delivery missions currently deployed.
                </div>
            `;
            return;
        }

        listElem.innerHTML = "";
        this.activeSupplyMissions.forEach(m => {
            const card = document.createElement("div");
            const isSelected = String(this.selectedSupplyMissionId) === String(m.missionId);
            card.className = `p-2 mb-2 rounded border ops-mission-card ${isSelected ? 'active-selected border-warning shadow-sm' : 'bg-white'}`;
            if (isSelected) {
                card.style.backgroundColor = '#fffbeb';
            }

            const statusBadge = m.deliveryStatus === "IN_TRANSIT"
                ? `<span class="badge bg-warning text-dark"><i class="bi bi-truck me-1"></i>IN TRANSIT</span>`
                : `<span class="badge bg-primary text-white"><i class="bi bi-box-arrow-right me-1"></i>DISPATCHED</span>`;

            const startDepotStr = (m.startDepotNames && m.startDepotNames.length > 0) ? m.startDepotNames.join(", ") : "Depot 1";
            const vehicleTitle = m.assignedVehicleRegistration || m.assignedVehicleName || "Delivery Truck";

            card.innerHTML = `
                <div class="d-flex justify-content-between align-items-center mb-1">
                    <strong class="small text-dark font-monospace">Mission #${escapeHtml(m.missionId)}</strong>
                    <div>${statusBadge}</div>
                </div>
                <div class="small text-muted d-flex justify-content-between mb-1">
                    <span>Plan #${m.planId} &bull; 🚚 <strong>${escapeHtml(vehicleTitle)}</strong></span>
                    <span class="badge bg-light text-dark border font-monospace" style="font-size: 10px;">${m.deliveredStops}/${m.totalStops} Done</span>
                </div>
                <div class="small text-secondary text-truncate" title="${escapeHtml(m.routeSummary || '')}">
                    <i class="bi bi-signpost-split me-1 text-warning"></i>${escapeHtml(m.routeSummary || (startDepotStr + ' Delivery'))}
                </div>
            `;

            card.addEventListener("click", () => {
                this.selectSupplyMission(m.missionId);
            });

            listElem.appendChild(card);
        });
    },

    showEdgeTooltip(event, edgeId) {
        const tooltip = document.getElementById("ops-map-hover-tooltip");
        if (!tooltip || !this.data || !Array.isArray(this.data.edges)) return;
        const edge = this.data.edges.find(e => e.edgeId === edgeId);
        if (!edge) return;

        const u = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.fromNode);
        const v = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.toNode);
        const uName = u ? (u.name || u.label || edge.fromNode) : edge.fromNode;
        const vName = v ? (v.name || v.label || edge.toNode) : edge.toNode;

        const statusBadge = edge.blocked
            ? `<span class="badge bg-danger"><i class="bi bi-exclamation-triangle-fill me-1"></i>BLOCKED</span>`
            : `<span class="badge bg-success">PASSABLE</span>`;

        tooltip.innerHTML = `
            <div class="d-flex justify-content-between align-items-center mb-1">
                <strong class="text-info font-monospace">${escapeHtml(edge.edgeId)}</strong>
                ${statusBadge}
            </div>
            <div class="text-light small mb-1">${escapeHtml(uName)} &harr; ${escapeHtml(vName)}</div>
            <div class="d-flex justify-content-between text-muted" style="font-size: 10.5px;">
                <span><i class="bi bi-arrows-expand me-1"></i>${edge.distanceKm} km</span>
                <span><i class="bi bi-clock me-1"></i>${edge.travelTimeMinutes} min</span>
            </div>
        `;

        this.moveEdgeTooltip(event);
        tooltip.style.display = "block";
    },

    moveEdgeTooltip(event) {
        const tooltip = document.getElementById("ops-map-hover-tooltip");
        if (!tooltip) return;
        const container = tooltip.parentElement;
        if (!container) return;
        const rect = container.getBoundingClientRect();
        const x = event.clientX - rect.left + 15;
        const y = event.clientY - rect.top + 15;
        tooltip.style.left = `${x}px`;
        tooltip.style.top = `${y}px`;
    },

    hideEdgeTooltip() {
        const tooltip = document.getElementById("ops-map-hover-tooltip");
        if (tooltip) tooltip.style.display = "none";
    },

    render() {
        const svg = document.getElementById(this.svgId);
        if (!svg || !this.data) return;

        const { nodes, edges, activeMissions } = this.data;
        const nodeMap = new Map();
        (nodes || []).forEach(n => {
            if (n.id) nodeMap.set(n.id, n);
            if (n.nodeId) nodeMap.set(n.nodeId, n);
            if (n.code) nodeMap.set(n.code, n);
            if (n.label) nodeMap.set(n.label, n);
        });

        // Resolve node coordinates robustly across ID styles (e.g. DEPOT_2, Depot 2, ZONE_4, Zone D)
        const resolveNodePoint = (key) => {
            if (!key) return null;
            const direct = nodeMap.get(key);
            if (direct && typeof direct.x === "number" && typeof direct.y === "number") return direct;

            const k = String(key).trim().toUpperCase();
            if (nodeMap.get(k)) return nodeMap.get(k);

            // Canonical node fallbacks matching standard Operations Map SVG topology
            if (k.includes("DEPOT 2") || k.includes("DEPOT_2") || k === "D2" || k.includes("FORWARD DEPOT 2")) {
                return nodeMap.get("DEPOT_2") || { x: 890, y: 420 };
            }
            if (k.includes("DEPOT 1") || k.includes("DEPOT_1") || k === "D1" || k.includes("LOGISTICS DEPOT 1") || k.includes("CENTRAL")) {
                return nodeMap.get("DEPOT_1") || { x: 90, y: 240 };
            }
            if (k.includes("ZONE 1") || k.includes("ZONE_1") || k.includes("ZONE A") || k === "ZA" || k.includes("NORTH BASIN")) {
                return nodeMap.get("ZONE_1") || { x: 270, y: 200 };
            }
            if (k.includes("ZONE 2") || k.includes("ZONE_2") || k.includes("ZONE B") || k === "ZB" || k.includes("EAST LEVEE")) {
                return nodeMap.get("ZONE_2") || { x: 570, y: 160 };
            }
            if (k.includes("ZONE 3") || k.includes("ZONE_3") || k.includes("ZONE C") || k === "ZC" || k.includes("SOUTH PLAIN")) {
                return nodeMap.get("ZONE_3") || { x: 270, y: 420 };
            }
            if (k.includes("ZONE 4") || k.includes("ZONE_4") || k.includes("ZONE D") || k === "ZD" || k.includes("LOWLAND") || k.includes("HIGHLAND")) {
                return nodeMap.get("ZONE_4") || { x: 630, y: 420 };
            }
            if (k.includes("HQ") || k.includes("STAGING")) {
                return nodeMap.get("HQ_STAGING") || { x: 100, y: 80 };
            }
            if (k.includes("SHELTER-1") || k.includes("S1")) return nodeMap.get("SHELTER-1") || { x: 420, y: 60 };
            if (k.includes("SHELTER-2") || k.includes("S2")) return nodeMap.get("SHELTER-2") || { x: 420, y: 290 };
            if (k.includes("SHELTER-3") || k.includes("S3")) return nodeMap.get("SHELTER-3") || { x: 810, y: 200 };
            if (k.includes("SHELTER-4") || k.includes("S4")) return nodeMap.get("SHELTER-4") || { x: 450, y: 520 };

            return null;
        };

        let svgHtml = `
            <defs>
                <filter id="ops-glow" x="-30%" y="-30%" width="160%" height="160%">
                    <feGaussianBlur in="SourceGraphic" stdDeviation="4" result="blur" />
                    <feMerge>
                        <feMergeNode in="blur" />
                        <feMergeNode in="SourceGraphic" />
                    </feMerge>
                </filter>
                <pattern id="ops-grid-pattern" width="40" height="40" patternUnits="userSpaceOnUse">
                    <circle cx="20" cy="20" r="1" fill="#334155" opacity="0.6"/>
                </pattern>
                <marker id="supply-arrow" viewBox="0 0 10 10" refX="6" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse">
                    <path d="M 0 1.5 L 8 5 L 0 8.5 z" fill="#f59e0b" />
                </marker>
            </defs>

            <!-- 1. Background Grid -->
            <rect width="1000" height="620" fill="url(#ops-grid-pattern)" />
            <rect width="1000" height="620" fill="none" stroke="#1e293b" stroke-width="2" />
        `;

        // 2. Base Waterway Edges Layer (Requirement 1: Clearly visible line, >=2px, light color)
        svgHtml += `<g id="ops-layer-edges">`;
        (edges || []).forEach(edge => {
            const u = nodeMap.get(edge.fromNode);
            const v = nodeMap.get(edge.toNode);
            if (!u || !v) return;

            const mx = (u.x + v.x) / 2;
            const my = (u.y + v.y) / 2;
            const tooltipContent = `Corridor ${edge.edgeId}: ${edge.distanceKm} km, ${edge.travelTimeMinutes} min (${edge.blocked ? 'BLOCKED' : 'PASSABLE'})`;

            if (edge.blocked) {
                // Blocked corridor: Red and dashed, at least 2px (3.5px wide)
                svgHtml += `
                    <line x1="${u.x}" y1="${u.y}" x2="${v.x}" y2="${v.y}"
                          stroke="#ef4444" stroke-width="3.5" stroke-dasharray="8 5" stroke-linecap="round"
                          class="ops-edge-hover" style="cursor: pointer;">
                        <title>${escapeHtml(tooltipContent)}</title>
                    </line>
                    <g class="ops-edge-badge" transform="translate(${mx}, ${my})" style="cursor: pointer;"
                       onclick="OperationsMapComponent.selectEdge('${escapeHtml(edge.edgeId)}'); OperationsMapComponent.promptEdgeAction('${escapeHtml(edge.edgeId)}');"
                       onmouseenter="OperationsMapComponent.showEdgeTooltip(event, '${escapeHtml(edge.edgeId)}')"
                       onmousemove="OperationsMapComponent.moveEdgeTooltip(event)"
                       onmouseleave="OperationsMapComponent.hideEdgeTooltip()">
                        <circle r="12" fill="#ef4444" stroke="#ffffff" stroke-width="1.8" />
                        <text text-anchor="middle" dominant-baseline="central" fill="#ffffff" font-size="11" font-weight="bold">⛔</text>
                        <rect x="-34" y="14" width="68" height="15" rx="3" fill="#1e293b" stroke="#ef4444" stroke-width="1" />
                        <text x="0" y="24" text-anchor="middle" fill="#fca5a5" font-size="8.5" font-weight="bold">${escapeHtml(edge.edgeId)} (${edge.distanceKm}k)</text>
                        <title>${escapeHtml(tooltipContent)}</title>
                    </g>
                `;
            } else {
                // Open corridor: Light blue line, at least 2px (2.8px wide), high contrast against dark background
                svgHtml += `
                    <line x1="${u.x}" y1="${u.y}" x2="${v.x}" y2="${v.y}"
                          stroke="#38bdf8" stroke-width="2.8" stroke-opacity="0.95" stroke-linecap="round"
                          class="ops-edge-hover" style="cursor: pointer;">
                        <title>${escapeHtml(tooltipContent)}</title>
                    </line>
                    <g class="ops-edge-badge" transform="translate(${mx}, ${my})" style="cursor: pointer;"
                       onclick="OperationsMapComponent.selectEdge('${escapeHtml(edge.edgeId)}'); OperationsMapComponent.promptEdgeAction('${escapeHtml(edge.edgeId)}');"
                       onmouseenter="OperationsMapComponent.showEdgeTooltip(event, '${escapeHtml(edge.edgeId)}')"
                       onmousemove="OperationsMapComponent.moveEdgeTooltip(event)"
                       onmouseleave="OperationsMapComponent.hideEdgeTooltip()">
                        <rect x="-32" y="-10" width="64" height="20" rx="4" fill="#0f172a" fill-opacity="0.92" stroke="#38bdf8" stroke-width="1.2" />
                        <text text-anchor="middle" dominant-baseline="central" fill="#7dd3fc" font-size="9.5" font-weight="bold">${escapeHtml(edge.edgeId)} &bull; ${edge.distanceKm}k</text>
                        <title>${escapeHtml(tooltipContent)}</title>
                    </g>
                `;
            }

            // Wider invisible hit-area for easy edge clicking and hover (26px wide)
            svgHtml += `
                <line x1="${u.x}" y1="${u.y}" x2="${v.x}" y2="${v.y}"
                      stroke="transparent" stroke-width="26" style="cursor: pointer;"
                      onclick="OperationsMapComponent.selectEdge('${escapeHtml(edge.edgeId)}'); OperationsMapComponent.promptEdgeAction('${escapeHtml(edge.edgeId)}');"
                      onmouseenter="OperationsMapComponent.showEdgeTooltip(event, '${escapeHtml(edge.edgeId)}')"
                      onmousemove="OperationsMapComponent.moveEdgeTooltip(event)"
                      onmouseleave="OperationsMapComponent.hideEdgeTooltip()">
                    <title>${escapeHtml(tooltipContent)}</title>
                </line>
            `;
        });
        svgHtml += `</g>`;

        // 3. Registered Custom Layers (Shared Extensibility)
        svgHtml += `<g id="ops-layer-custom">`;
        this.layers.forEach((layer, id) => {
            try {
                // Custom layer render hook
            } catch (e) {
                console.error(`Error rendering custom layer ${id}:`, e);
            }
        });
        svgHtml += `</g>`;

        // 4. Active Mission Routes & Alternative Proposed Paths
        svgHtml += `<g id="ops-layer-mission-routes">`;
        (activeMissions || []).forEach(m => {
            if (Array.isArray(m.waypoints) && m.waypoints.length >= 2) {
                const pts = m.waypoints.map(w => nodeMap.get(w)).filter(Boolean);
                if (pts.length >= 2) {
                    const ptsStr = pts.map(p => `${p.x},${p.y}`).join(" ");
                    svgHtml += `
                        <polyline points="${ptsStr}" fill="none" stroke="#06b6d4" stroke-width="5"
                                  stroke-linecap="round" stroke-linejoin="round" opacity="0.85"
                                  filter="url(#ops-glow)" style="cursor: pointer;"
                                  onclick="OperationsMapComponent.selectMission('${escapeHtml(m.missionId)}')" />
                        <polyline points="${ptsStr}" fill="none" stroke="transparent" stroke-width="24"
                                  style="cursor: pointer;"
                                  onclick="OperationsMapComponent.selectMission('${escapeHtml(m.missionId)}')" />
                    `;
                }
            }

            if (m.revisedPlanId && Array.isArray(m.revisedWaypoints) && m.revisedWaypoints.length >= 2) {
                const revPts = m.revisedWaypoints.map(w => nodeMap.get(w)).filter(Boolean);
                if (revPts.length >= 2) {
                    const revPtsStr = revPts.map(p => `${p.x},${p.y}`).join(" ");
                    svgHtml += `
                        <polyline points="${revPtsStr}" fill="none" stroke="#eab308" stroke-width="4"
                                  stroke-dasharray="7 5" stroke-linecap="round" stroke-linejoin="round" opacity="0.95"
                                  style="cursor: pointer;"
                                  onclick="OperationsMapComponent.selectMission('${escapeHtml(m.missionId)}')" />
                    `;
                }
            }
        });

        // 4b. Active Supply Delivery Mission Routes (Land-Road Network)
        svgHtml += `<g id="ops-layer-supply-routes">`;
        (this.activeSupplyMissions || []).forEach(sm => {
            let waypointsList = Array.isArray(sm.waypoints) && sm.waypoints.length >= 2 ? [...sm.waypoints] : [];
            if (waypointsList.length < 2) {
                // Fall back to Start Depot -> Ordered Delivery Stops
                const startNode = (sm.startDepotNodeKeys && sm.startDepotNodeKeys[0])
                    || (sm.startDepotNames && sm.startDepotNames[0])
                    || "DEPOT_1";
                waypointsList.push(startNode);
                if (Array.isArray(sm.stops) && sm.stops.length > 0) {
                    sm.stops.forEach(s => {
                        const stopNode = s.zoneNodeKey || s.zoneName || ("ZONE_" + s.zoneId);
                        if (waypointsList[waypointsList.length - 1] !== stopNode) {
                            waypointsList.push(stopNode);
                        }
                    });
                }
            }

            const pts = waypointsList.map(resolveNodePoint).filter(Boolean);
            if (pts.length >= 2) {
                const ptsStr = pts.map(p => `${p.x},${p.y}`).join(" ");
                const isSelected = String(this.selectedSupplyMissionId) === String(sm.missionId);
                const strokeWidth = isSelected ? 6.0 : 4.5;
                const strokeColor = isSelected ? "#fbbf24" : "#f59e0b";

                let arrowsHtml = "";
                for (let i = 0; i < pts.length - 1; i++) {
                    const p1 = pts[i];
                    const p2 = pts[i + 1];
                    const midX = (p1.x + p2.x) / 2;
                    const midY = (p1.y + p2.y) / 2;
                    const angle = Math.atan2(p2.y - p1.y, p2.x - p1.x) * (180 / Math.PI);
                    arrowsHtml += `
                        <g id="ops-supply-arrow-${escapeHtml(sm.missionId)}-${i}" transform="translate(${midX}, ${midY}) rotate(${angle})" style="pointer-events: none;">
                            <polygon points="-5,-4 5,0 -5,4" fill="#fbbf24" stroke="#78350f" stroke-width="0.8" />
                        </g>
                    `;
                }

                svgHtml += `
                    <g id="ops-supply-mission-route-${escapeHtml(sm.missionId)}" class="ops-supply-mission-route">
                        <polyline id="ops-supply-route-line-${escapeHtml(sm.missionId)}"
                                  points="${ptsStr}" fill="none" stroke="${strokeColor}" stroke-width="${strokeWidth}"
                                  stroke-linecap="round" stroke-linejoin="round" opacity="0.92"
                                  marker-mid="url(#supply-arrow)" marker-end="url(#supply-arrow)"
                                  filter="url(#ops-glow)" style="cursor: pointer;"
                                  onclick="OperationsMapComponent.selectSupplyMission('${escapeHtml(sm.missionId)}')" />
                        <polyline id="ops-supply-route-hit-${escapeHtml(sm.missionId)}"
                                  points="${ptsStr}" fill="none" stroke="transparent" stroke-width="26"
                                  style="cursor: pointer;"
                                  onclick="OperationsMapComponent.selectSupplyMission('${escapeHtml(sm.missionId)}')">
                            <title>Supply Mission #${escapeHtml(sm.missionId)}: ${escapeHtml(sm.routeSummary || '')}</title>
                        </polyline>
                        <g id="ops-supply-arrows-${escapeHtml(sm.missionId)}">
                            ${arrowsHtml}
                        </g>
                    </g>
                `;
            }
        });
        svgHtml += `</g>`;

        // 5. Boat Markers for Active Rescue Missions
        svgHtml += `<g id="ops-layer-boat-markers">`;
        (activeMissions || []).forEach(m => {
            const pos = m.markerPosition || { x: 270, y: 200, stageLabel: m.stage };
            const boatTitle = m.boatName || m.boatId || "Rescue Boat";
            svgHtml += `
                <g id="ops-rescue-boat-marker-${escapeHtml(m.missionId)}" transform="translate(${pos.x}, ${pos.y})" style="cursor: pointer;"
                   onclick="OperationsMapComponent.selectMission('${escapeHtml(m.missionId)}')">
                    <circle r="18" fill="rgba(6, 182, 212, 0.25)" stroke="#06b6d4" stroke-width="2" class="ops-pulse-ring" />
                    <circle r="12" fill="#0891b2" stroke="#ffffff" stroke-width="2" />
                    <text text-anchor="middle" dominant-baseline="central" font-size="11">⛵</text>
                    <g transform="translate(0, -22)">
                        <rect x="-44" y="-8" width="88" height="16" rx="4" fill="#0f172a" fill-opacity="0.9" stroke="#06b6d4" stroke-width="1" />
                        <text x="0" y="3" text-anchor="middle" fill="#67e8f9" font-size="8.5" font-weight="bold">${escapeHtml(boatTitle)}</text>
                    </g>
                </g>
            `;
        });
        svgHtml += `</g>`;

        // 5b. Truck Markers for Active Supply Delivery Missions
        svgHtml += `<g id="ops-layer-truck-markers">`;
        (this.activeSupplyMissions || []).forEach(sm => {
            const startDepotKey = (sm.startDepotNodeKeys && sm.startDepotNodeKeys[0]) || "DEPOT_1";
            const defaultPos = resolveNodePoint(startDepotKey) || { x: 90, y: 240 };
            const pos = sm.markerPosition || { x: defaultPos.x, y: defaultPos.y, stageLabel: sm.deliveryStatus };
            const vehicleTitle = sm.assignedVehicleRegistration || sm.assignedVehicleName || ("Truck #" + sm.missionId);
            const isSelected = String(this.selectedSupplyMissionId) === String(sm.missionId);
            const ringStroke = isSelected ? "#fbbf24" : "#d97706";
            const ringWidth = isSelected ? 3.0 : 2.0;

            svgHtml += `
                <g id="ops-supply-truck-marker-${escapeHtml(sm.missionId)}" transform="translate(${pos.x}, ${pos.y})" style="cursor: pointer;"
                   onclick="OperationsMapComponent.selectSupplyMission('${escapeHtml(sm.missionId)}')">
                    <circle r="19" fill="rgba(245, 158, 11, 0.28)" stroke="${ringStroke}" stroke-width="${ringWidth}" class="ops-pulse-ring" />
                    <circle r="13" fill="#d97706" stroke="#ffffff" stroke-width="2.2" />
                    <text text-anchor="middle" dominant-baseline="central" font-size="11">🚚</text>
                    <g transform="translate(0, -22)">
                        <rect x="-48" y="-8" width="96" height="16" rx="4" fill="#0f172a" fill-opacity="0.92" stroke="${ringStroke}" stroke-width="1.2" />
                        <text x="0" y="3" text-anchor="middle" fill="#fde68a" font-size="8.5" font-weight="bold">${escapeHtml(vehicleTitle)}</text>
                    </g>
                    <title>Supply Mission #${escapeHtml(sm.missionId)}: ${escapeHtml(vehicleTitle)} (${escapeHtml(pos.description || sm.deliveryStatus)})</title>
                </g>
            `;
        });
        svgHtml += `</g>`;

        // 6. Nodes with Distinct Shapes & Light Colours with Light Outline (Requirement 2)
        svgHtml += `<g id="ops-layer-nodes">`;
        (nodes || []).forEach(node => {
            const nodeKey = node.nodeId || node.id;
            const nodeType = (node.type || '').toUpperCase();
            const isClosedOrFull = node.status && node.status !== 'OPEN';

            let fillColor = node.fillColor || node.color;
            let strokeColor = node.strokeColor || node.bgColor || '#ffffff';
            let textColor = '#ffffff';

            if (nodeType === 'DEPOT') {
                fillColor = '#fb923c'; // distinct light orange
                strokeColor = '#ffffff'; // light outline
                textColor = '#7c2d12';
            } else if (nodeType === 'ZONE') {
                fillColor = '#38bdf8'; // distinct light blue
                strokeColor = '#ffffff'; // light outline
                textColor = '#0c4a6e';
            } else if (nodeType === 'SHELTER') {
                if (isClosedOrFull) {
                    fillColor = '#94a3b8'; // grey shield if closed or full
                    strokeColor = '#f1f5f9'; // light outline
                    textColor = '#1e293b';
                } else {
                    fillColor = '#4ade80'; // distinct light green
                    strokeColor = '#ffffff'; // light outline
                    textColor = '#14532d';
                }
            } else {
                // HQ Command Staging
                fillColor = '#c084fc'; // distinct light purple
                strokeColor = '#ffffff'; // light outline
                textColor = '#3b0764';
            }

            const codeLabel = node.code || (node.label && node.label.length <= 3 ? node.label : nodeKey);
            const displayName = node.name || node.label || nodeKey;

            svgHtml += `<g class="ops-node-group" transform="translate(${node.x}, ${node.y})" style="cursor: pointer;" onclick="OperationsMapComponent.selectNode('${escapeHtml(nodeKey)}')">`;

            if (node.shape === "SQUARE") {
                // Depot: Square
                svgHtml += `<rect x="-19" y="-19" width="38" height="38" rx="4" fill="${fillColor}" stroke="${strokeColor}" stroke-width="2.5" />`;
            } else if (node.shape === "HEXAGON") {
                // Zone: Hexagon
                svgHtml += `<polygon points="0,-23 20,-11.5 20,11.5 0,23 -20,11.5 -20,-11.5" fill="${fillColor}" stroke="${strokeColor}" stroke-width="2.5" />`;
            } else if (node.shape === "SHIELD") {
                // Shelter: Shield
                svgHtml += `<path d="M 0,-21 L 19,-10.5 L 19,6 Q 19,21 0,25 Q -19,21 -19,6 L -19,-10.5 Z" fill="${fillColor}" stroke="${strokeColor}" stroke-width="2.5" />`;
            } else {
                // HQ Command: Diamond
                svgHtml += `<polygon points="0,-23 23,0 0,23 -23,0" fill="${fillColor}" stroke="${strokeColor}" stroke-width="2.5" />`;
            }

            // High contrast text inside icon
            svgHtml += `<text text-anchor="middle" dominant-baseline="central" fill="${textColor}" font-size="11.5" font-weight="900">${escapeHtml(codeLabel)}</text>`;

            // Node name label below shape
            svgHtml += `<text x="0" y="34" text-anchor="middle" fill="#ffffff" font-size="10.5" font-weight="600" style="text-shadow: 0 1px 3px rgba(0,0,0,0.8);">${escapeHtml(displayName)}</text>`;

            // Capacity / status sub-label
            if (nodeType === 'SHELTER') {
                if (isClosedOrFull) {
                    svgHtml += `<text x="0" y="47" text-anchor="middle" fill="#fca5a5" font-size="9" font-weight="bold">(${escapeHtml(node.status)})</text>`;
                } else if (node.capacity) {
                    svgHtml += `<text x="0" y="47" text-anchor="middle" fill="#93c5fd" font-size="9">${node.occupancy || node.currentOccupancy || 0}/${node.capacity} Occupants</text>`;
                }
            }

            svgHtml += `<title>${escapeHtml(displayName)} (${escapeHtml(nodeType)}) - ${escapeHtml(node.status || 'OPEN')}</title>`;
            svgHtml += `</g>`;
        });
        svgHtml += `</g>`;

        svg.innerHTML = svgHtml;

        // Execute custom layer rendering hooks
        const customGroup = svg.getElementById("ops-layer-custom");
        if (customGroup) {
            this.layers.forEach((layer, id) => {
                try {
                    layer.render(customGroup, this.data, this);
                } catch (e) {
                    console.error(`Error executing layer render for ${id}:`, e);
                }
            });
        }
    },

    selectMission(missionId) {
        this.selectedMissionId = missionId;
        this.selectedSupplyMissionId = null;
        this.selectedEdgeId = null;
        this.selectedNodeId = null;

        const badge = document.getElementById("ops-map-inspector-badge");
        if (badge) {
            badge.textContent = "MISSION";
            badge.className = "badge bg-info text-dark";
        }

        const content = document.getElementById("ops-map-inspector-content");
        if (!content || !this.data || !Array.isArray(this.data.activeMissions)) return;

        const m = this.data.activeMissions.find(x => x.missionId === missionId);
        if (!m) {
            content.innerHTML = `<div class="text-muted small">Mission ${escapeHtml(missionId)} details unavailable.</div>`;
            return;
        }

        const stageLabel = (m.markerPosition && m.markerPosition.stageLabel) ? m.markerPosition.stageLabel : m.stage;
        const posDesc = (m.markerPosition && m.markerPosition.description) ? m.markerPosition.description : "In transit";

        let revisedSection = "";
        if (m.revisedPlanId) {
            revisedSection = `
                <div class="alert alert-danger p-2 mb-2 mt-2 border-danger">
                    <div class="d-flex align-items-center gap-1 mb-1">
                        <i class="bi bi-exclamation-triangle-fill text-danger"></i>
                        <strong class="text-danger small">Corridor Obstruction Detected</strong>
                    </div>
                    <div class="tiny text-dark mb-1">
                        Proposed replanned route: <strong>${(m.revisedWaypoints || []).join(' &rarr; ')}</strong>
                        to <strong>${escapeHtml(m.revisedShelterName || 'Shelter')}</strong>.
                    </div>
                    <button class="btn btn-warning btn-sm w-100 fw-bold mt-1 shadow-sm" onclick="OperationsMapComponent.approveRevisedPlan('${escapeHtml(m.revisedPlanId)}')">
                        <i class="bi bi-check-circle-fill me-1"></i>Approve Revised Plan &amp; Resume
                    </button>
                </div>
            `;
        }

        content.innerHTML = `
            <div class="mb-2 pb-2 border-bottom">
                <div class="d-flex justify-content-between align-items-start">
                    <h6 class="fw-bold mb-0 text-dark font-monospace">${escapeHtml(m.missionId)}</h6>
                    <span class="badge ${m.status === 'BLOCKED' ? 'bg-danger' : 'bg-success'}">${escapeHtml(m.status)}</span>
                </div>
                <small class="text-muted">Rescue Mission for <strong>Request #${m.requestId}</strong></small>
            </div>

            <div class="row g-2 small mb-2">
                <div class="col-6">
                    <span class="text-muted d-block tiny">Assigned Boat:</span>
                    <strong class="text-dark">${escapeHtml(m.boatName || m.boatId || 'Rescue Craft')}</strong>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Rescue Crew / Team:</span>
                    <strong class="text-dark">${escapeHtml(m.teamName || m.teamId || 'Tactical Team')}</strong>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Starting Depot:</span>
                    <span class="badge bg-warning text-dark font-monospace">${escapeHtml(m.startDepot || 'Depot 1')}</span>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Destination Shelter:</span>
                    <strong class="text-dark">${escapeHtml(m.destinationShelterName || m.destinationShelterId || 'Designated Shelter')}</strong>
                </div>
                <div class="col-12">
                    <span class="text-muted d-block tiny">Mission Stage:</span>
                    <span class="badge bg-primary font-monospace">${escapeHtml(stageLabel)}</span>
                    <div class="text-secondary tiny mt-1"><i class="bi bi-geo-alt me-1"></i>${escapeHtml(posDesc)}</div>
                </div>
            </div>

            <div class="p-2 bg-light rounded border small mb-2">
                <div class="fw-semibold text-dark tiny mb-1">Authoritative Waterway Route:</div>
                <div class="font-monospace text-primary small">${(m.waypoints || []).join(' &rarr; ')}</div>
                <div class="text-muted tiny mt-1">${m.distanceKm} km &bull; ${m.travelTimeMinutes} min estimated transit</div>
            </div>

            ${revisedSection}
        `;

        this.renderMissionsList();
        this.renderSupplyMissionsList();
        this.render();
    },

    selectNode(nodeId) {
        this.selectedNodeId = nodeId;
        this.selectedMissionId = null;
        this.selectedSupplyMissionId = null;
        this.selectedEdgeId = null;

        const badge = document.getElementById("ops-map-inspector-badge");
        if (badge) {
            badge.textContent = "NODE";
            badge.className = "badge bg-secondary";
        }

        const content = document.getElementById("ops-map-inspector-content");
        if (!content || !this.data || !Array.isArray(this.data.nodes)) return;

        const node = this.data.nodes.find(n => (n.nodeId || n.id) === nodeId);
        if (!node) return;

        const nodeKey = node.nodeId || node.id;
        const displayName = node.name || node.label || nodeKey;
        const connectedEdges = (this.data.edges || []).filter(e => e.fromNode === nodeKey || e.toNode === nodeKey);

        content.innerHTML = `
            <div class="mb-2 pb-2 border-bottom">
                <div class="d-flex justify-content-between align-items-start">
                    <h6 class="fw-bold mb-0 text-dark">${escapeHtml(displayName)}</h6>
                    <span class="badge bg-dark">${escapeHtml(node.type)}</span>
                </div>
                <small class="text-muted font-monospace">${escapeHtml(nodeKey)} &bull; ${escapeHtml(node.shape)}</small>
            </div>

            <div class="row g-2 small mb-2">
                <div class="col-6">
                    <span class="text-muted d-block tiny">Status:</span>
                    <span class="badge ${node.status === 'OPEN' ? 'bg-success' : 'bg-danger'}">${escapeHtml(node.status)}</span>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Grid Coordinates:</span>
                    <span class="font-monospace text-dark">(${node.x}, ${node.y})</span>
                </div>
                ${node.capacity ? `
                <div class="col-12">
                    <span class="text-muted d-block tiny">Capacity Occupancy:</span>
                    <div class="progress mt-1" style="height: 14px;">
                        <div class="progress-bar ${node.status === 'FULL' ? 'bg-danger' : 'bg-success'}" style="width: ${Math.min(100, Math.round(((node.occupancy || node.currentOccupancy || 0) / node.capacity) * 100))}%;">
                            ${node.occupancy || node.currentOccupancy || 0} / ${node.capacity}
                        </div>
                    </div>
                </div>
                ` : ''}
            </div>

            <div class="small fw-semibold text-muted mb-1 tiny">Connected Corridors (${connectedEdges.length}):</div>
            <div class="list-group list-group-flush border rounded small" style="max-height: 120px; overflow-y: auto;">
                ${connectedEdges.map(e => `
                    <div class="list-group-item list-group-item-action py-1 px-2 d-flex justify-content-between align-items-center"
                         style="cursor: pointer;" onclick="OperationsMapComponent.selectEdge('${escapeHtml(e.edgeId)}'); OperationsMapComponent.promptEdgeAction('${escapeHtml(e.edgeId)}')">
                        <span class="font-monospace text-dark small">${escapeHtml(e.edgeId)}</span>
                        <span>
                            <span class="badge ${e.blocked ? 'bg-danger' : 'bg-light text-dark border'}">${e.blocked ? 'BLOCKED' : e.distanceKm + 'km'}</span>
                        </span>
                    </div>
                `).join('')}
            </div>
        `;

        this.renderMissionsList();
        this.renderSupplyMissionsList();
        this.render();
    },

    selectEdge(edgeId) {
        this.selectedEdgeId = edgeId;
        this.selectedMissionId = null;
        this.selectedSupplyMissionId = null;
        this.selectedNodeId = null;

        const badge = document.getElementById("ops-map-inspector-badge");
        if (badge) {
            badge.textContent = "CORRIDOR";
            badge.className = "badge bg-warning text-dark";
        }

        const content = document.getElementById("ops-map-inspector-content");
        if (!content || !this.data || !Array.isArray(this.data.edges)) return;

        const edge = this.data.edges.find(e => e.edgeId === edgeId);
        if (!edge) return;

        const u = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.fromNode);
        const v = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.toNode);
        const uName = u ? (u.name || u.label || edge.fromNode) : edge.fromNode;
        const vName = v ? (v.name || v.label || edge.toNode) : edge.toNode;

        content.innerHTML = `
            <div class="mb-2 pb-2 border-bottom">
                <div class="d-flex justify-content-between align-items-start">
                    <h6 class="fw-bold mb-0 font-monospace text-dark">Corridor ${escapeHtml(edge.edgeId)}</h6>
                    <span class="badge ${edge.blocked ? 'bg-danger' : 'bg-success'}">${edge.blocked ? 'BLOCKED' : 'PASSABLE'}</span>
                </div>
                <small class="text-muted">${escapeHtml(uName)} &harr; ${escapeHtml(vName)}</small>
            </div>

            <div class="row g-2 small mb-3">
                <div class="col-6">
                    <span class="text-muted d-block tiny">Waterway Distance:</span>
                    <strong class="text-dark fs-6">${edge.distanceKm} km</strong>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Estimated Transit:</span>
                    <strong class="text-dark fs-6">${edge.travelTimeMinutes} min</strong>
                </div>
                <div class="col-12">
                    <span class="text-muted d-block tiny">Connecting Endpoints:</span>
                    <div class="p-1 bg-light rounded border font-monospace small">${escapeHtml(edge.fromNode)} &harr; ${escapeHtml(edge.toNode)}</div>
                </div>
            </div>

            <button class="btn btn-sm ${edge.blocked ? 'btn-success' : 'btn-danger'} w-100 fw-bold shadow-sm" onclick="OperationsMapComponent.promptEdgeAction('${escapeHtml(edge.edgeId)}')">
                <i class="bi ${edge.blocked ? 'bi-check-circle' : 'bi-slash-circle'} me-1"></i>
                ${edge.blocked ? 'Reopen Corridor (Unblock)' : 'Mark Impassable (Block Corridor)'}
            </button>
        `;

        this.renderMissionsList();
        this.renderSupplyMissionsList();
        this.render();
    },

    selectSupplyMission(missionId) {
        this.selectedSupplyMissionId = missionId;
        this.selectedMissionId = null;
        this.selectedEdgeId = null;
        this.selectedNodeId = null;

        const badge = document.getElementById("ops-map-inspector-badge");
        if (badge) {
            badge.textContent = "SUPPLY MISSION";
            badge.className = "badge bg-warning text-dark";
        }

        const content = document.getElementById("ops-map-inspector-content");
        if (!content || !Array.isArray(this.activeSupplyMissions)) return;

        const sm = this.activeSupplyMissions.find(x => String(x.missionId) === String(missionId));
        if (!sm) {
            content.innerHTML = `<div class="text-muted small">Supply Mission #${escapeHtml(missionId)} details unavailable.</div>`;
            return;
        }

        const stageLabel = (sm.markerPosition && sm.markerPosition.stageLabel) ? sm.markerPosition.stageLabel : sm.deliveryStatus;
        const posDesc = (sm.markerPosition && sm.markerPosition.description) ? sm.markerPosition.description : "In transit";
        const startDepotsStr = (sm.startDepotNames && sm.startDepotNames.length > 0) ? sm.startDepotNames.join(", ") : "Depot 1";

        const stopsHtml = (sm.stops || []).map(s => {
            let stopBadge = `<span class="badge bg-secondary">PENDING</span>`;
            if (s.status === "DELIVERED") {
                stopBadge = `<span class="badge bg-success"><i class="bi bi-check-circle-fill me-1"></i>DELIVERED</span>`;
            } else if (s.status === "ARRIVED") {
                stopBadge = `<span class="badge bg-info text-dark"><i class="bi bi-geo-alt-fill me-1"></i>ARRIVED</span>`;
            } else if (s.status === "FAILED") {
                stopBadge = `<span class="badge bg-danger"><i class="bi bi-x-circle-fill me-1"></i>FAILED</span>`;
            }

            const allocDetails = (s.allocations && s.allocations.length > 0)
                ? s.allocations.map(a => `<span class="badge bg-light text-dark border me-1">${a.allocatedQuantity} ${escapeHtml(a.unit || '')} ${escapeHtml(a.supplyItemType || '')}</span>`).join('')
                : `<span class="text-muted tiny">${escapeHtml(s.allocationsSummary || 'No supplies')}</span>`;

            return `
                <div class="list-group-item py-2 px-2 bg-white">
                    <div class="d-flex justify-content-between align-items-center mb-1">
                        <span class="fw-bold small text-dark">Stop ${s.stopSequence}: ${escapeHtml(s.zoneName)}</span>
                        <div>${stopBadge}</div>
                    </div>
                    <div class="tiny text-muted d-flex flex-wrap gap-1 align-items-center">
                        <i class="bi bi-box-seam me-1 text-primary"></i>${allocDetails}
                    </div>
                </div>
            `;
        }).join('');

        content.innerHTML = `
            <div class="mb-2 pb-2 border-bottom">
                <div class="d-flex justify-content-between align-items-start">
                    <h6 class="fw-bold mb-0 text-dark font-monospace">Supply Mission #${escapeHtml(sm.missionId)}</h6>
                    <span class="badge ${sm.deliveryStatus === 'IN_TRANSIT' ? 'bg-warning text-dark' : 'bg-primary'}">${escapeHtml(sm.deliveryStatus)}</span>
                </div>
                <small class="text-muted">Associated with <strong>Delivery Plan #${sm.planId}</strong></small>
            </div>

            <div class="row g-2 small mb-2">
                <div class="col-6">
                    <span class="text-muted d-block tiny">Assigned Vehicle:</span>
                    <strong class="text-dark font-monospace">${escapeHtml(sm.assignedVehicleRegistration || 'UNASSIGNED')}</strong>
                    <div class="tiny text-secondary">${escapeHtml(sm.assignedVehicleName || '')}</div>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Vehicle Type:</span>
                    <strong class="text-dark">${escapeHtml(sm.assignedVehicleType || 'CARGO TRUCK')}</strong>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Starting Depot(s):</span>
                    <span class="badge bg-warning text-dark font-monospace">${escapeHtml(startDepotsStr)}</span>
                </div>
                <div class="col-6">
                    <span class="text-muted d-block tiny">Delivery Progress:</span>
                    <span class="badge bg-info text-dark font-monospace">${sm.deliveredStops}/${sm.totalStops} Delivered (${sm.pendingStops} Pending, ${sm.failedStops} Failed)</span>
                </div>
                <div class="col-12">
                    <span class="text-muted d-block tiny">Current Movement Status:</span>
                    <span class="badge bg-primary font-monospace">${escapeHtml(stageLabel)}</span>
                    <div class="text-secondary tiny mt-1"><i class="bi bi-geo-alt me-1"></i>${escapeHtml(posDesc)}</div>
                </div>
            </div>

            <div class="p-2 bg-light rounded border small mb-2">
                <div class="fw-semibold text-dark tiny mb-1"><i class="bi bi-signpost-split me-1 text-warning"></i>Land Road Journey:</div>
                <div class="font-monospace text-primary small">${escapeHtml(sm.routeSummary || '')}</div>
                <div class="text-muted tiny mt-1">${sm.totalDistanceKm} km &bull; ~${sm.totalTravelTimeMinutes} min transit time</div>
            </div>

            <div class="small fw-semibold text-muted mb-1 tiny">Ordered Delivery Stops &amp; Allocations:</div>
            <div class="list-group list-group-flush border rounded small" style="max-height: 140px; overflow-y: auto;">
                ${stopsHtml || '<div class="p-2 text-muted tiny">No stops planned</div>'}
            </div>
        `;

        this.renderMissionsList();
        this.renderSupplyMissionsList();
        this.render();
    },

    promptEdgeAction(edgeId) {
        this.selectedEdgeId = edgeId;
        if (!this.data || !Array.isArray(this.data.edges)) return;

        const edge = this.data.edges.find(e => e.edgeId === edgeId);
        if (!edge) return;

        const u = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.fromNode);
        const v = (this.data.nodes || []).find(n => (n.nodeId || n.id) === edge.toNode);
        const uName = u ? (u.name || u.label || edge.fromNode) : edge.fromNode;
        const vName = v ? (v.name || v.label || edge.toNode) : edge.toNode;

        // Update modal elements
        const modalIdElem = document.getElementById("ops-map-modal-edge-id");
        if (modalIdElem) modalIdElem.textContent = edge.edgeId;

        const modalStatusElem = document.getElementById("ops-map-modal-edge-status");
        if (modalStatusElem) {
            modalStatusElem.textContent = edge.blocked ? "BLOCKED / HAZARD" : "PASSABLE / OPEN";
            modalStatusElem.className = `badge ${edge.blocked ? 'bg-danger' : 'bg-success'}`;
        }

        const modalDistElem = document.getElementById("ops-map-modal-edge-dist");
        if (modalDistElem) modalDistElem.textContent = `${edge.distanceKm} km`;

        const modalTimeElem = document.getElementById("ops-map-modal-edge-time");
        if (modalTimeElem) modalTimeElem.textContent = `${edge.travelTimeMinutes} min`;

        const modalNodesElem = document.getElementById("ops-map-modal-edge-nodes");
        if (modalNodesElem) modalNodesElem.textContent = `${uName} ↔ ${vName}`;

        const confirmBtn = document.getElementById("btn-ops-map-confirm-edge-action");
        if (confirmBtn) {
            if (edge.blocked) {
                confirmBtn.textContent = "Confirm Reopen (Unblock)";
                confirmBtn.className = "btn btn-sm btn-success fw-bold";
            } else {
                confirmBtn.textContent = "Confirm Block Corridor";
                confirmBtn.className = "btn btn-sm btn-danger fw-bold";
            }
        }

        const modalEl = document.getElementById("modal-ops-map-edge-confirm");
        if (modalEl) {
            const modalInstance = bootstrap.Modal.getOrCreateInstance(modalEl);
            modalInstance.show();
        }

        this.selectEdge(edgeId);
    },

    async confirmEdgeAction() {
        if (!this.selectedEdgeId || !this.data || !Array.isArray(this.data.edges)) return;
        const edge = this.data.edges.find(e => e.edgeId === this.selectedEdgeId);
        if (!edge) return;

        if (edge.blocked) {
            await this.unblockEdge(edge.edgeId);
        } else {
            await this.blockEdge(edge.edgeId);
        }
    },

    async blockEdge(edgeId) {
        try {
            const res = await fetch(`/api/rescue-operations/map/edges/${encodeURIComponent(edgeId)}/block?actor=OPERATIONS_MAP`, {
                method: "POST"
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.error || `HTTP ${res.status}`);
            }

            const modalEl = document.getElementById("modal-ops-map-edge-confirm");
            if (modalEl) {
                const modal = bootstrap.Modal.getInstance(modalEl);
                if (modal) modal.hide();
            }

            const popup = document.getElementById("ops-map-edge-popup");
            if (popup) popup.style.display = "none";

            await this.loadData();

            if (typeof loadRescueOperationsView === "function") {
                loadRescueOperationsView();
            }

        } catch (err) {
            alert(`Failed to block corridor ${edgeId}: ${err.message}`);
        }
    },

    async unblockEdge(edgeId) {
        try {
            const res = await fetch(`/api/rescue-operations/map/edges/${encodeURIComponent(edgeId)}/unblock?actor=OPERATIONS_MAP`, {
                method: "POST"
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.error || `HTTP ${res.status}`);
            }

            const modalEl = document.getElementById("modal-ops-map-edge-confirm");
            if (modalEl) {
                const modal = bootstrap.Modal.getInstance(modalEl);
                if (modal) modal.hide();
            }

            const popup = document.getElementById("ops-map-edge-popup");
            if (popup) popup.style.display = "none";

            await this.loadData();

            if (typeof loadRescueOperationsView === "function") {
                loadRescueOperationsView();
            }

        } catch (err) {
            alert(`Failed to unblock corridor ${edgeId}: ${err.message}`);
        }
    },

    async approveRevisedPlan(revisedPlanId) {
        if (!revisedPlanId) return;
        try {
            const res = await fetch(`/api/rescue-operations/plans/${encodeURIComponent(revisedPlanId)}/approve-revised?actor=OPERATIONS_MAP`, {
                method: "POST"
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.error || `HTTP ${res.status}`);
            }

            alert(`Revised Plan ${revisedPlanId} approved successfully!\n\nCorridor route updated and active mission resumed.`);
            await this.loadData();

            if (typeof loadRescueOperationsView === "function") {
                loadRescueOperationsView();
            }

        } catch (err) {
            alert(`Failed to approve revised plan: ${err.message}`);
        }
    }
};

async function loadOperationsMapView() {
    await window.OperationsMapComponent.loadData();
}


