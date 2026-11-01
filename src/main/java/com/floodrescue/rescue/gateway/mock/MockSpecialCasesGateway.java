package com.floodrescue.rescue.gateway.mock;

import com.floodrescue.rescue.gateway.SpecialCasesGateway;
import com.floodrescue.rescue.gateway.dto.ReplanningEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * [DEMO DATA - SPECIAL CASES MOCK]
 * Development mock simulating dynamic alerts and condition updates.
 */
@Component
public class MockSpecialCasesGateway implements SpecialCasesGateway {

    private static final Logger log = LoggerFactory.getLogger(MockSpecialCasesGateway.class);

    private final List<Consumer<ReplanningEvent>> listeners = new CopyOnWriteArrayList<>();
    private final List<ReplanningEvent> eventHistory = new CopyOnWriteArrayList<>();

    @Override
    public void registerListener(Consumer<ReplanningEvent> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    public void publishEvent(ReplanningEvent event) {
        if (event == null) return;
        eventHistory.add(event);
        log.info("[DEMO DATA - SPECIAL CASES MOCK] Publishing condition change alert: {}", event);
        for (Consumer<ReplanningEvent> listener : listeners) {
            try {
                listener.accept(event);
            } catch (Exception ex) {
                log.error("[DEMO DATA - SPECIAL CASES MOCK] Error dispatching event to listener", ex);
            }
        }
    }

    @Override
    public List<ReplanningEvent> getRecentEvents() {
        return Collections.unmodifiableList(new ArrayList<>(eventHistory));
    }
}

