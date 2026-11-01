package com.floodrescue.rescue.domain.model;

import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Domain entity representing an operational field rescue/evacuation mission.
 * Created exclusively from an approved RescuePlan.
 */
public class RescueMission {

    private final String missionId;
    private String planId;
    private final Long requestId;
    private final String correlationId;

    private MissionStatus status;
    private MissionStage currentStage;
    private final Map<MissionStage, LocalDateTime> stageTimestamps;
    private final List<String> operationalLog;

    private final LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private String failureOrBlockReason;

    public RescueMission(String missionId, String planId, Long requestId, String correlationId) {
        if (missionId == null || missionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Mission ID cannot be null or empty");
        }
        if (planId == null || planId.trim().isEmpty()) {
            throw new IllegalArgumentException("Approved Plan ID cannot be null or empty");
        }
        if (requestId == null) {
            throw new IllegalArgumentException("Target emergency request ID cannot be null");
        }
        this.missionId = missionId.trim();
        this.planId = planId.trim();
        this.requestId = requestId;
        this.correlationId = correlationId != null ? correlationId : "N/A";
        this.status = MissionStatus.PLANNED;
        this.currentStage = MissionStage.PLAN_APPROVED;
        this.stageTimestamps = new LinkedHashMap<>();
        this.operationalLog = new ArrayList<>();
        this.createdAt = LocalDateTime.now();
        this.stageTimestamps.put(MissionStage.PLAN_APPROVED, this.createdAt);
        this.operationalLog.add(String.format("[%s] Mission created from approved Plan %s", this.createdAt, planId));
    }

    public synchronized void dispatch(String actor) {
        advanceToStage(MissionStage.DISPATCHED, MissionStatus.DISPATCHED, actor, "Rescue units dispatched to target coordinates");
    }

    public synchronized void arriveAtScene(String actor) {
        advanceToStage(MissionStage.ARRIVED_AT_SCENE, MissionStatus.IN_PROGRESS, actor, "Rescue units arrived on scene");
    }

    public synchronized void startEvacuation(String actor) {
        advanceToStage(MissionStage.EVACUATION_STARTED, MissionStatus.IN_PROGRESS, actor, "Evacuation / extraction commenced");
    }

    public synchronized void arriveAtShelter(String actor) {
        advanceToStage(MissionStage.ARRIVED_AT_SHELTER, MissionStatus.IN_PROGRESS, actor, "Evacuee transport arrived at destination shelter");
    }

    public synchronized void confirmCompletion(String actor) {
        advanceToStage(MissionStage.COMPLETION_CONFIRMED, MissionStatus.COMPLETED, actor, "Field mission completion confirmed");
        this.completedAt = LocalDateTime.now();
    }

    public synchronized void block(String reason, String actor) {
        this.status = MissionStatus.BLOCKED;
        this.failureOrBlockReason = reason != null ? reason : "Operational blockage reported";
        this.operationalLog.add(String.format("[%s] [OPERATOR: %s] MISSION BLOCKED: %s",
                LocalDateTime.now(), actor != null ? actor : "SYSTEM", this.failureOrBlockReason));
    }

    public synchronized void cancel(String reason, String actor) {
        this.status = MissionStatus.CANCELLED;
        this.failureOrBlockReason = reason != null ? reason : "Mission cancelled by command";
        this.completedAt = LocalDateTime.now();
        this.operationalLog.add(String.format("[%s] [OPERATOR: %s] MISSION CANCELLED: %s",
                LocalDateTime.now(), actor != null ? actor : "SYSTEM", this.failureOrBlockReason));
    }

    public synchronized void resume(String actor) {
        if (this.status != MissionStatus.BLOCKED) {
            throw new IllegalStateException("Only a BLOCKED mission can be resumed");
        }
        this.status = MissionStatus.IN_PROGRESS;
        this.failureOrBlockReason = null;
        this.operationalLog.add(String.format("[%s] [OPERATOR: %s] Mission resumed from blockage",
                LocalDateTime.now(), actor != null ? actor : "SYSTEM"));
    }

    public synchronized void updatePlan(String newPlanId, String actor) {
        if (newPlanId == null || newPlanId.trim().isEmpty()) {
            throw new IllegalArgumentException("New Plan ID cannot be null or empty");
        }
        String old = this.planId;
        this.planId = newPlanId.trim();
        this.operationalLog.add(String.format("[%s] [OPERATOR: %s] PLAN REVISED: %s -> %s",
                LocalDateTime.now(), actor != null ? actor : "SYSTEM", old, this.planId));
    }

    private synchronized void advanceToStage(MissionStage nextStage, MissionStatus nextStatus, String actor, String logNote) {
        if (this.status == MissionStatus.COMPLETED || this.status == MissionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot advance a mission in terminal state: " + this.status);
        }
        if (!this.currentStage.canTransitionTo(nextStage)) {
            throw new IllegalStateException(String.format("Invalid stage transition from %s to %s", this.currentStage, nextStage));
        }

        this.currentStage = nextStage;
        this.status = nextStatus;
        LocalDateTime now = LocalDateTime.now();
        this.stageTimestamps.put(nextStage, now);
        this.operationalLog.add(String.format("[%s] [OPERATOR: %s] STAGE -> %s: %s",
                now, actor != null ? actor : "SYSTEM", nextStage.getDisplayLabel(), logNote));
    }

    public String getMissionId() {
        return missionId;
    }

    public String getPlanId() {
        return planId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public synchronized MissionStatus getStatus() {
        return status;
    }

    public synchronized MissionStage getCurrentStage() {
        return currentStage;
    }

    public synchronized Map<MissionStage, LocalDateTime> getStageTimestamps() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(stageTimestamps));
    }

    public synchronized List<String> getOperationalLog() {
        return Collections.unmodifiableList(new ArrayList<>(operationalLog));
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public String getFailureOrBlockReason() {
        return failureOrBlockReason;
    }

    public boolean isTerminal() {
        return status == MissionStatus.COMPLETED || status == MissionStatus.CANCELLED;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RescueMission that)) return false;
        return Objects.equals(missionId, that.missionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(missionId);
    }

    @Override
    public String toString() {
        return String.format("RescueMission[%s for Plan %s: Status=%s, Stage=%s]",
                missionId, planId, status, currentStage.getDisplayLabel());
    }
}

