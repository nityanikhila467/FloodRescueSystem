package com.floodrescue.rescue.gateway;

import com.floodrescue.rescue.gateway.dto.ReplanningEvent;

import java.util.List;
import java.util.function.Consumer;

/**
 * Interface receiving dynamic notifications and replanning alerts from the Special Cases module.
 */
public interface SpecialCasesGateway {

    /**
     * Registers a listener to receive replanning triggers.
     */
    void registerListener(Consumer<ReplanningEvent> listener);

    /**
     * Publishes a simulated condition change notification.
     */
    void publishEvent(ReplanningEvent event);

    /**
     * Retrieves the audit log of recent special case events.
     */
    List<ReplanningEvent> getRecentEvents();
}

