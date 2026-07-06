package com.cpz.sim.runtime;

/**
 * @author CPZ
 */
public record RuntimeOptions(
        int playbackPeriodMillis,
        int maxStepsPerUpdate
) {

    public RuntimeOptions {
        if (playbackPeriodMillis <= 0)
            throw new IllegalArgumentException("playbackPeriodMillis must be greater than zero.");
        if (maxStepsPerUpdate <= 0)
            throw new IllegalArgumentException("maxStepsPerUpdate must be greater than zero.");
    }

    public static RuntimeOptions defaults() {
        return new RuntimeOptions(200, 5);
    }

}
