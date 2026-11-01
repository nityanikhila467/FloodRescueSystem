package com.floodrescue.supply.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.dto.DeliveryPlanCandidateDTO;

import java.util.List;
import java.util.Map;

/**
 * Service interface for generating, evaluating, and comparing delivery plan routing
 * and sourcing candidate strategies (Single Depot, Split Missions, Multi-Pickup Tour).
 */
public interface DeliveryCandidateRoutingService {

    /**
     * Blueprint for constructing a DeliveryPlan entity from an evaluated candidate.
     */
    record CandidatePlanBlueprint(
            DeliveryPlanCandidateDTO candidateDTO,
            Depot sourceDepot,
            List<OrderedStopDef> stops,
            Map<String, Double> depotAllocations, // "depotId:ITEM_TYPE" -> quantity
            List<CandidatePlanBlueprint> splitMissionBlueprints // if candidate is SPLIT_MISSIONS
    ) {}

    record OrderedStopDef(
            int stopSequence,
            com.floodrescue.model.Zone zone,
            List<StopItemAllocationDef> allocations
    ) {}

    record StopItemAllocationDef(
            Long requestId,
            com.floodrescue.supply.domain.enums.SupplyItemType itemType,
            double demandQuantity,
            double allocatedQuantity,
            String unit,
            Long supplyingDepotId
    ) {}

    /**
     * Evaluates candidates for the provided canonical requests.
     *
     * @param requests              canonical emergency requests requiring relief
     * @param requestedStartDepotId optional operator-preferred start depot
     * @return evaluation result containing best candidate blueprint and all candidate summaries
     */
    CandidateEvaluationResult evaluateCandidates(List<EmergencyRequest> requests, Long requestedStartDepotId);

    record CandidateEvaluationResult(
            CandidatePlanBlueprint bestBlueprint,
            List<DeliveryPlanCandidateDTO> allCandidates,
            String selectionReason
    ) {}
}

