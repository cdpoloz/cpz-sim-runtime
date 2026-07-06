package com.cpz.sim.runtime;

import com.cpz.sim.foundation.time.SimulationTick;

/**
 * @author CPZ
 */
@FunctionalInterface
public interface RuntimeTickListener {
    void onTickCompleted(SimulationTick tick);
}
