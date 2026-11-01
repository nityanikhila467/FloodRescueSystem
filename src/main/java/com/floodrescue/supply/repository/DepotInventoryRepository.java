package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DepotInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for DepotInventory stock records.
 */
@Repository
public interface DepotInventoryRepository extends JpaRepository<DepotInventory, Long> {

    List<DepotInventory> findByDepotDepotId(Long depotId);

    Optional<DepotInventory> findByDepotDepotIdAndSupplyItemType(Long depotId, SupplyItemType supplyItemType);

    List<DepotInventory> findBySupplyItemType(SupplyItemType supplyItemType);

    List<DepotInventory> findByDepotDepotIdAndAvailableQuantityGreaterThan(Long depotId, double minQuantity);
}

