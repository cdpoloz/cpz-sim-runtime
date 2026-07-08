package com.cpz.sim.runtime;

import com.cpz.sim.foundation.time.SimulationTick;

/**
 * Listener notified after each completed simulation tick.
 *
 * <p>Listeners are invoked by {@link SimulationRuntime} after the engine finishes a tick, whether
 * that tick came from {@link SimulationRuntime#update()} or {@link SimulationRuntime#stepOnce()}.
 * This keeps snapshot capture and other domain-specific reactions outside the runtime itself.</p>
 */
@FunctionalInterface
public interface RuntimeTickListener {

    /**
     * Called after a simulation tick has completed.
     *
     * @param tick completed simulation tick
     */
    void onTickCompleted(SimulationTick tick);
}
