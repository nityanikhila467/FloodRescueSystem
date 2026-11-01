package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for DeliveryVehicle resources.
 */
@Repository
public interface DeliveryVehicleRepository extends JpaRepository<DeliveryVehicle, Long> {

    List<DeliveryVehicle> findByActiveTrue();

    List<DeliveryVehicle> findByActiveTrueAndAvailableTrue();

    Optional<DeliveryVehicle> findByRegistrationNumber(String registrationNumber);

    List<DeliveryVehicle> findByVehicleType(VehicleType vehicleType);
}

