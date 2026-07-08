package com.cpz.sim.runtime;

/**
 * Configuration for {@link SimulationRuntime}.
 *
 * <p>The runtime uses these values to translate elapsed real time into simulation engine
 * steps while remaining single-threaded and driven by the owning application loop.</p>
 *
 * @param playbackPeriodMillis real-time delay, in milliseconds, between scheduled simulation
 *                             steps during playback; must be greater than zero
 * @param maxStepsPerUpdate maximum number of simulation steps that one
 *                          {@link SimulationRuntime#update()} call may execute when catching up
 *                          on elapsed real time; must be greater than zero
 */
public record RuntimeOptions(
        int playbackPeriodMillis,
        int maxStepsPerUpdate
) {

    /**
     * Creates runtime options.
     *
     * @throws IllegalArgumentException if {@code playbackPeriodMillis <= 0} or
     *                                  {@code maxStepsPerUpdate <= 0}
     */
    public RuntimeOptions {
        if (playbackPeriodMillis <= 0)
            throw new IllegalArgumentException("playbackPeriodMillis must be greater than zero.");
        if (maxStepsPerUpdate <= 0)
            throw new IllegalArgumentException("maxStepsPerUpdate must be greater than zero.");
    }

    /**
     * Returns the default runtime configuration.
     *
     * <p>The defaults target interactive playback with one simulation step every 200 ms of
     * real time and a per-update catch-up limit of 5 steps.</p>
     *
     * @return default runtime options
     */
    public static RuntimeOptions defaults() {
        return new RuntimeOptions(200, 5);
    }

}
