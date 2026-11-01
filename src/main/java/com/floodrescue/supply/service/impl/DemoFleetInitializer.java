package com.floodrescue.supply.service.impl;

import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Seeds verified [DEMO DATA] rescue boats and fleet vehicles into DeliveryVehicleRepository.
 * Ensures Transport Fleet contains shared operational boats across all profiles and test contexts.
 */
@Component
public class DemoFleetInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoFleetInitializer.class);

    private final DeliveryVehicleRepository vehicleRepository;

    public DemoFleetInitializer(DeliveryVehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedDemoBoatsIfAbsent();
    }

    @Transactional
    public void seedDemoBoatsIfAbsent() {
        seedBoat("BOAT-01", "[DEMO DATA] Zodiac Swift-1", 6, 0.3, true, 600.0, 3.0, "[DEMO DATA] Zodiac Swift-1 inflatable rescue boat");
        seedBoat("BOAT-02", "[DEMO DATA] Rescue RIB-Alpha", 14, 0.5, true, 1200.0, 5.0, "[DEMO DATA] Rescue RIB-Alpha rigid-hulled inflatable boat");
        seedBoat("BOAT-03", "[DEMO DATA] Flood Flat-Bottom 1", 22, 0.4, false, 2000.0, 8.0, "[DEMO DATA] Flood Flat-Bottom 1 aluminum boat");
        seedBoat("BOAT-04", "[DEMO DATA] Evacuation Barge Atlas", 35, 0.7, false, 4000.0, 15.0, "[DEMO DATA] Evacuation Barge Atlas heavy transport barge");
    }

    private void seedBoat(String reg, String name, int cap, double draft, boolean swift, double weight, double vol, String desc) {
        if (vehicleRepository.findByRegistrationNumber(reg).isEmpty()) {
            DeliveryVehicle boat = new DeliveryVehicle(reg, VehicleType.BOAT, weight, vol, true, true, desc);
            boat.setName(name);
            boat.setPassengerCapacity(cap);
            boat.setDraftDepthMeters(draft);
            boat.setSwiftWaterCapable(swift);
            vehicleRepository.save(boat);
            log.info("Initialized shared [DEMO DATA] boat in Transport Fleet: {} ({})", reg, name);
        }
    }
}

