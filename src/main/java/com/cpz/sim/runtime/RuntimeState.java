package com.cpz.sim.runtime;

/**
 * Lifecycle state of a {@link SimulationRuntime}.
 */
public enum RuntimeState {

    /**
     * Playback is stopped and the simulation engine is in its reset state.
     */
    STOPPED,

    /**
     * Playback is paused and the current simulation state is preserved.
     */
    PAUSED,

    /**
     * Playback is active and {@link SimulationRuntime#update()} may advance simulation ticks.
     */
    RUNNING

}
