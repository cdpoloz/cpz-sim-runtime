package com.cpz.runtime;

import com.cpz.sim.runtime.RuntimeOptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
/**
 * @author CPZ
 */
class RuntimeOptionsTest {

    @Test
    void shouldCreateRuntimeOptionsWithValidValues() {
        RuntimeOptions options = new RuntimeOptions(200, 5);
        assertEquals(200, options.playbackPeriodMillis());
        assertEquals(5, options.maxStepsPerUpdate());
    }

    @Test
    void defaultsShouldUseRecommendedInitialValues() {
        RuntimeOptions options = RuntimeOptions.defaults();
        assertEquals(200, options.playbackPeriodMillis());
        assertEquals(5, options.maxStepsPerUpdate());
    }

    @Test
    void shouldRejectZeroPlaybackPeriodMillis() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeOptions(0, 5)
        );
    }

    @Test
    void shouldRejectNegativePlaybackPeriodMillis() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeOptions(-1, 5)
        );
    }

    @Test
    void shouldRejectZeroMaxStepsPerUpdate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeOptions(200, 0)
        );
    }

    @Test
    void shouldRejectNegativeMaxStepsPerUpdate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuntimeOptions(200, -1)
        );
    }
}
