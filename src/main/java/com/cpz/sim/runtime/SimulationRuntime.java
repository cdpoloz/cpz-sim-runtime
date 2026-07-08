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
 * Real-time playback controller for a {@link SimulationEngine}.
 *
 * <p>{@code cpz-sim-runtime} is a small, domain-agnostic runtime layer that controls when a
 * simulation engine advances. Simulated time is defined by the engine's
 * {@link com.cpz.sim.foundation.time.SimulationClock}; runtime playback time is the real-world
 * delay between engine steps, configured with {@code playbackPeriodMillis}.</p>
 *
 * <p>This runtime is single-threaded. It does not create a background thread and does not drive
 * itself. The owning application loop is responsible for calling {@link #update()} repeatedly,
 * for example once per UI frame.</p>
 */
public final class SimulationRuntime {

    private final SimulationEngine engine;
    private final FixedStepTimer timer;
    private final List<RuntimeTickListener> tickListeners = new ArrayList<>();

    private RuntimeState state;
    private int playbackPeriodMillis;
    private int maxStepsPerUpdate;

    /**
     * Creates a runtime that uses the system clock for real-time playback.
     *
     * @param engine simulation engine controlled by this runtime
     * @param options playback configuration
     */
    public SimulationRuntime(SimulationEngine engine, RuntimeOptions options) {
        this(engine, options, new SystemTimeSource());
    }

    /**
     * Creates a runtime with an explicit time source.
     *
     * @param engine simulation engine controlled by this runtime
     * @param options playback configuration
     * @param timeSource real-time source used to accumulate playback time
     * @throws NullPointerException if any argument is {@code null}
     */
    public SimulationRuntime(SimulationEngine engine, RuntimeOptions options, TimeSource timeSource) {
        this.engine = Objects.requireNonNull(engine, "engine must not be null.");
        Objects.requireNonNull(options, "options must not be null.");
        Objects.requireNonNull(timeSource, "timeSource must not be null.");
        this.playbackPeriodMillis = options.playbackPeriodMillis();
        this.maxStepsPerUpdate = options.maxStepsPerUpdate();
        this.timer = new FixedStepTimer(timeSource, playbackPeriodMillis);
        this.state = RuntimeState.STOPPED;
    }

    /**
     * Starts or resumes runtime playback.
     *
     * <p>After this call, elapsed real time begins accumulating and subsequent
     * {@link #update()} calls may advance one or more simulation ticks.</p>
     */
    public void play() {
        if (state == RuntimeState.RUNNING) return;
        timer.start();
        state = RuntimeState.RUNNING;
    }

    /**
     * Pauses runtime playback without resetting the simulation state.
     *
     * <p>While paused, {@link #update()} returns {@code 0} and real-time accumulation is stopped
     * until {@link #play()} is called again.</p>
     */
    public void pause() {
        if (state != RuntimeState.RUNNING) return;
        timer.stop();
        state = RuntimeState.PAUSED;
    }

    /**
     * Stops playback and resets the engine.
     *
     * <p>This clears accumulated playback time, resets the underlying simulation engine, and sets
     * the runtime state to {@link RuntimeState#STOPPED}.</p>
     */
    public void stop() {
        timer.stop();
        timer.reset();
        engine.reset();
        state = RuntimeState.STOPPED;
    }

    /**
     * Advances exactly one simulation tick manually.
     *
     * <p>This method is intended for manual stepping while stopped or paused. It is not allowed
     * while playback is running.</p>
     *
     * @return the completed simulation tick
     * @throws IllegalStateException if called while the runtime is running
     */
    public SimulationTick stepOnce() {
        if (state == RuntimeState.RUNNING)
            throw new IllegalStateException("Cannot step manually while runtime is running.");
        SimulationTick tick = engine.step();
        notifyTickCompleted(tick);
        state = RuntimeState.PAUSED;
        return tick;
    }

    /**
     * Advances the engine according to elapsed real time.
     *
     * <p>If playback is running, this method executes zero or more simulation steps depending on
     * how many playback periods have elapsed since the previous updates. No call executes more
     * than {@code maxStepsPerUpdate} steps.</p>
     *
     * @return number of simulation steps executed during this call
     */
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

    /**
     * Registers a tick listener.
     *
     * <p>Listeners are called after each completed simulation tick.</p>
     *
     * @param listener listener to add
     * @throws NullPointerException if {@code listener} is {@code null}
     */
    public void addTickListener(RuntimeTickListener listener) {
        tickListeners.add(Objects.requireNonNull(listener, "listener must not be null."));
    }

    /**
     * Unregisters a tick listener.
     *
     * @param listener listener to remove
     */
    public void removeTickListener(RuntimeTickListener listener) {
        tickListeners.remove(listener);
    }

    /**
     * Returns the current runtime state.
     *
     * @return runtime state
     */
    public RuntimeState getState() {
        return state;
    }

    /**
     * Returns the engine's current simulation tick.
     *
     * @return current simulation tick
     */
    public SimulationTick currentTick() {
        return engine.currentTick();
    }

    /**
     * Returns the real-time playback period, in milliseconds.
     *
     * <p>This is the target real-world delay between simulation steps while playback is running.
     * It does not change the simulated duration represented by each tick.</p>
     *
     * @return playback period in milliseconds
     */
    public long getPlaybackPeriodMillis() {
        return playbackPeriodMillis;
    }

    /**
     * Changes the real-time playback period.
     *
     * @param playbackPeriodMillis playback period in milliseconds; must be greater than zero
     * @throws IllegalArgumentException if {@code playbackPeriodMillis <= 0}
     */
    public void setPlaybackPeriodMillis(int playbackPeriodMillis) {
        if (playbackPeriodMillis <= 0)
            throw new IllegalArgumentException("playbackPeriodMillis must be greater than zero.");
        this.playbackPeriodMillis = playbackPeriodMillis;
        timer.setStepMillis(playbackPeriodMillis);
    }

    /**
     * Returns the maximum number of simulation steps allowed per {@link #update()} call.
     *
     * @return maximum steps per update
     */
    public int getMaxStepsPerUpdate() {
        return maxStepsPerUpdate;
    }

    /**
     * Changes the per-update catch-up limit.
     *
     * <p>This value caps how many steps {@link #update()} may execute in one call when multiple
     * playback periods have elapsed.</p>
     *
     * @param maxStepsPerUpdate maximum steps per update; must be greater than zero
     * @throws IllegalArgumentException if {@code maxStepsPerUpdate <= 0}
     */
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
