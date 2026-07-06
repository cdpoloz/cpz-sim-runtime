package com.cpz.sim.runtime;

import com.cpz.sim.foundation.engine.SimulationEngine;
import com.cpz.sim.foundation.time.SimulationTick;
import com.cpz.utils.time.FixedStepTimer;
import com.cpz.utils.time.SystemTimeSource;
import com.cpz.utils.time.TimeSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author CPZ
 */
public final class SimulationRuntime {

    private final SimulationEngine engine;
    private final FixedStepTimer timer;
    private final List<RuntimeTickListener> tickListeners = new ArrayList<>();

    private RuntimeState state;
    private int playbackPeriodMillis;
    private int maxStepsPerUpdate;

    public SimulationRuntime(SimulationEngine engine, RuntimeOptions options) {
        this(engine, options, new SystemTimeSource());
    }

    public SimulationRuntime(SimulationEngine engine, RuntimeOptions options, TimeSource timeSource) {
        this.engine = Objects.requireNonNull(engine, "engine must not be null.");
        Objects.requireNonNull(options, "options must not be null.");
        Objects.requireNonNull(timeSource, "timeSource must not be null.");
        this.playbackPeriodMillis = options.playbackPeriodMillis();
        this.maxStepsPerUpdate = options.maxStepsPerUpdate();
        this.timer = new FixedStepTimer(timeSource, playbackPeriodMillis);
        this.state = RuntimeState.STOPPED;
    }

    public void play() {
        if (state == RuntimeState.RUNNING) return;
        timer.start();
        state = RuntimeState.RUNNING;
    }

    public void pause() {
        if (state != RuntimeState.RUNNING) return;
        timer.stop();
        state = RuntimeState.PAUSED;
    }

    public void stop() {
        timer.stop();
        timer.reset();
        engine.reset();
        state = RuntimeState.STOPPED;
    }

    public SimulationTick stepOnce() {
        if (state == RuntimeState.RUNNING)
            throw new IllegalStateException("Cannot step manually while runtime is running.");
        SimulationTick tick = engine.step();
        notifyTickCompleted(tick);
        state = RuntimeState.PAUSED;
        return tick;
    }

    public int update() {
        if (state != RuntimeState.RUNNING) return 0;
        int executedSteps = 0;
        while (executedSteps < maxStepsPerUpdate && timer.pollStep()) {
            SimulationTick tick = engine.step();
            notifyTickCompleted(tick);
            executedSteps++;
        }
        return executedSteps;
    }

    public void addTickListener(RuntimeTickListener listener) {
        tickListeners.add(Objects.requireNonNull(listener, "listener must not be null."));
    }

    public void removeTickListener(RuntimeTickListener listener) {
        tickListeners.remove(listener);
    }

    public RuntimeState getState() {
        return state;
    }

    public SimulationTick currentTick() {
        return engine.currentTick();
    }

    public long getPlaybackPeriodMillis() {
        return playbackPeriodMillis;
    }

    public void setPlaybackPeriodMillis(int playbackPeriodMillis) {
        if (playbackPeriodMillis <= 0)
            throw new IllegalArgumentException("playbackPeriodMillis must be greater than zero.");
        this.playbackPeriodMillis = playbackPeriodMillis;
        timer.setStepMillis(playbackPeriodMillis);
    }

    public int getMaxStepsPerUpdate() {
        return maxStepsPerUpdate;
    }

    public void setMaxStepsPerUpdate(int maxStepsPerUpdate) {
        if (maxStepsPerUpdate <= 0)
            throw new IllegalArgumentException("maxStepsPerUpdate must be greater than zero.");
        this.maxStepsPerUpdate = maxStepsPerUpdate;
    }

    private void notifyTickCompleted(SimulationTick tick) {
        List<RuntimeTickListener> listenersSnapshot = List.copyOf(tickListeners);
        for (RuntimeTickListener listener : listenersSnapshot) listener.onTickCompleted(tick);
    }

}
