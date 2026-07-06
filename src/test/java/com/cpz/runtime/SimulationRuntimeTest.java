package com.cpz.runtime;

import com.cpz.sim.foundation.engine.Simulatable;
import com.cpz.sim.foundation.engine.SimulationEngine;
import com.cpz.sim.foundation.time.SimulationClock;
import com.cpz.sim.foundation.time.SimulationTick;
import com.cpz.sim.runtime.RuntimeOptions;
import com.cpz.sim.runtime.RuntimeState;
import com.cpz.sim.runtime.RuntimeTickListener;
import com.cpz.sim.runtime.SimulationRuntime;
import com.cpz.utils.time.TimeSource;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author CPZ
 */
class SimulationRuntimeTest {

    @Test
    void playShouldEnterRunningState() {
        TestContext context = new TestContext();
        context.runtime.play();
        assertEquals(RuntimeState.RUNNING, context.runtime.getState());
    }

    @Test
    void pauseShouldEnterPausedState() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.runtime.pause();
        assertEquals(RuntimeState.PAUSED, context.runtime.getState());
    }

    @Test
    void stopShouldResetEngineAndEnterStoppedState() {
        TestContext context = new TestContext();
        context.runtime.stepOnce();
        assertEquals(1, context.system.updateCount);
        assertEquals(1, context.runtime.currentTick().index());
        context.runtime.stop();
        assertEquals(RuntimeState.STOPPED, context.runtime.getState());
        assertEquals(0, context.runtime.currentTick().index());
        assertEquals(1, context.system.resetCount);
    }

    @Test
    void stepOnceShouldAdvanceExactlyOneTickWhenStopped() {
        TestContext context = new TestContext();
        SimulationTick tick = context.runtime.stepOnce();
        assertEquals(RuntimeState.PAUSED, context.runtime.getState());
        assertEquals(1, tick.index());
        assertEquals(1, context.system.updateCount);
        assertSame(tick, context.system.lastTick);
    }

    @Test
    void stepOnceShouldAdvanceExactlyOneTickWhenPaused() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.runtime.pause();
        SimulationTick tick = context.runtime.stepOnce();
        assertEquals(RuntimeState.PAUSED, context.runtime.getState());
        assertEquals(1, tick.index());
        assertEquals(1, context.system.updateCount);
    }

    @Test
    void stepOnceShouldFailWhileRunning() {
        TestContext context = new TestContext();
        context.runtime.play();
        assertThrows(IllegalStateException.class, context.runtime::stepOnce);
    }

    @Test
    void updateShouldDoNothingWhileStopped() {
        TestContext context = new TestContext();
        context.timeSource.advanceMillis(1_000);
        int executedSteps = context.runtime.update();
        assertEquals(0, executedSteps);
        assertEquals(0, context.system.updateCount);
        assertEquals(0, context.runtime.currentTick().index());
    }

    @Test
    void updateShouldDoNothingWhilePaused() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.runtime.pause();
        context.timeSource.advanceMillis(1_000);
        int executedSteps = context.runtime.update();
        assertEquals(0, executedSteps);
        assertEquals(0, context.system.updateCount);
        assertEquals(0, context.runtime.currentTick().index());
    }

    @Test
    void updateShouldAdvanceOneTickWhenOneFixedStepIsAvailable() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.timeSource.advanceMillis(200);
        int executedSteps = context.runtime.update();
        assertEquals(1, executedSteps);
        assertEquals(1, context.system.updateCount);
        assertEquals(1, context.runtime.currentTick().index());
    }

    @Test
    void updateShouldNotAdvanceWhenPlaybackPeriodHasNotElapsed() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.timeSource.advanceMillis(199);
        int executedSteps = context.runtime.update();
        assertEquals(0, executedSteps);
        assertEquals(0, context.system.updateCount);
        assertEquals(0, context.runtime.currentTick().index());
    }

    @Test
    void updateShouldAdvanceMultipleTicksWhenMultipleFixedStepsAreAvailable() {
        TestContext context = new TestContext();
        context.runtime.play();
        context.timeSource.advanceMillis(600);
        int executedSteps = context.runtime.update();
        assertEquals(3, executedSteps);
        assertEquals(3, context.system.updateCount);
        assertEquals(3, context.runtime.currentTick().index());
    }

    @Test
    void updateShouldRespectMaxStepsPerUpdate() {
        TestContext context = new TestContext(new RuntimeOptions(200, 2));
        context.runtime.play();
        context.timeSource.advanceMillis(1_000);
        int firstUpdateSteps = context.runtime.update();
        int secondUpdateSteps = context.runtime.update();
        int thirdUpdateSteps = context.runtime.update();
        assertEquals(2, firstUpdateSteps);
        assertEquals(2, secondUpdateSteps);
        assertEquals(1, thirdUpdateSteps);
        assertEquals(5, context.system.updateCount);
        assertEquals(5, context.runtime.currentTick().index());
    }

    @Test
    void setPlaybackPeriodMillisShouldChangePlaybackSpeed() {
        TestContext context = new TestContext();
        context.runtime.setPlaybackPeriodMillis(100);
        context.runtime.play();
        context.timeSource.advanceMillis(100);
        int executedSteps = context.runtime.update();
        assertEquals(1, executedSteps);
        assertEquals(1, context.system.updateCount);
        assertEquals(100, context.runtime.getPlaybackPeriodMillis());
    }

    @Test
    void setPlaybackPeriodMillisShouldRejectInvalidValues() {
        TestContext context = new TestContext();
        assertThrows(
                IllegalArgumentException.class,
                () -> context.runtime.setPlaybackPeriodMillis(0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> context.runtime.setPlaybackPeriodMillis(-1)
        );
    }

    @Test
    void setMaxStepsPerUpdateShouldRejectInvalidValues() {
        TestContext context = new TestContext();
        assertThrows(
                IllegalArgumentException.class,
                () -> context.runtime.setMaxStepsPerUpdate(0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> context.runtime.setMaxStepsPerUpdate(-1)
        );
    }

    @Test
    void tickListenersShouldBeCalledAfterEachCompletedStep() {
        TestContext context = new TestContext();
        List<SimulationTick> receivedTicks = new ArrayList<>();
        context.runtime.addTickListener(receivedTicks::add);
        context.runtime.play();
        context.timeSource.advanceMillis(600);
        int executedSteps = context.runtime.update();
        assertEquals(3, executedSteps);
        assertEquals(3, receivedTicks.size());
        assertEquals(1, receivedTicks.get(0).index());
        assertEquals(2, receivedTicks.get(1).index());
        assertEquals(3, receivedTicks.get(2).index());
    }

    @Test
    void removedTickListenersShouldNotBeCalled() {
        TestContext context = new TestContext();
        List<SimulationTick> receivedTicks = new ArrayList<>();
        RuntimeTickListener listener = receivedTicks::add;
        context.runtime.addTickListener(listener);
        context.runtime.removeTickListener(listener);
        context.runtime.play();
        context.timeSource.advanceMillis(200);
        int executedSteps = context.runtime.update();
        assertEquals(1, executedSteps);
        assertTrue(receivedTicks.isEmpty());
    }

    @Test
    void constructorShouldRejectNullEngine() {
        ManualTimeSource timeSource = new ManualTimeSource();
        assertThrows(
                NullPointerException.class,
                () -> new SimulationRuntime(
                        null,
                        RuntimeOptions.defaults(),
                        timeSource
                )
        );
    }

    @Test
    void constructorShouldRejectNullOptions() {
        SimulationEngine engine = new SimulationEngine(
                new SimulationClock(Duration.ofMinutes(30))
        );
        ManualTimeSource timeSource = new ManualTimeSource();
        assertThrows(
                NullPointerException.class,
                () -> new SimulationRuntime(
                        engine,
                        null,
                        timeSource
                )
        );
    }

    @Test
    void constructorShouldRejectNullTimeSource() {
        SimulationEngine engine = new SimulationEngine(
                new SimulationClock(Duration.ofMinutes(30))
        );
        assertThrows(
                NullPointerException.class,
                () -> new SimulationRuntime(
                        engine,
                        RuntimeOptions.defaults(),
                        null
                )
        );
    }

    private static final class TestContext {

        private final ManualTimeSource timeSource;
        private final CountingSystem system;
        private final SimulationRuntime runtime;

        private TestContext() {
            this(RuntimeOptions.defaults());
        }

        private TestContext(RuntimeOptions options) {
            this.timeSource = new ManualTimeSource();
            this.system = new CountingSystem();
            SimulationClock clock = new SimulationClock(Duration.ofMinutes(30));
            SimulationEngine engine = new SimulationEngine(clock);
            engine.register(system);
            this.runtime = new SimulationRuntime(engine, options, timeSource);
        }
    }

    private static final class ManualTimeSource implements TimeSource {

        private long nowNanos;

        @Override
        public long nowNanos() {
            return nowNanos;
        }

        private void advanceMillis(long millis) {
            nowNanos += TimeUnit.MILLISECONDS.toNanos(millis);
        }
    }

    private static final class CountingSystem implements Simulatable {

        private int updateCount;
        private int resetCount;
        private SimulationTick lastTick;

        @Override
        public void update(SimulationTick tick) {
            updateCount++;
            lastTick = tick;
        }

        @Override
        public void reset() {
            resetCount++;
            lastTick = null;
        }
    }

}
