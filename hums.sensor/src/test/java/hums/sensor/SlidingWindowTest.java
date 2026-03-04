package hums.sensor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SlidingWindow}.
 *
 * Coverage targets: capacity enforcement, eviction, stream averages,
 * null rejection, and edge cases with a single-element window.
 */
class SlidingWindowTest {

    private SlidingWindow window;

    @BeforeEach
    void setUp() {
        window = new SlidingWindow(5); // small capacity for fast tests
    }

    // ------------------------------------------------------------------
    // Construction
    // ------------------------------------------------------------------

    @Test
    void constructor_defaultCapacity_isHundred() {
        SlidingWindow w = new SlidingWindow();
        assertEquals(100, w.capacity());
    }

    @Test
    void constructor_negativeCapacity_throws() {
        assertThrows(IllegalArgumentException.class, () -> new SlidingWindow(-1));
    }

    @Test
    void constructor_zeroCapacity_throws() {
        assertThrows(IllegalArgumentException.class, () -> new SlidingWindow(0));
    }

    // ------------------------------------------------------------------
    // Add / size / isEmpty
    // ------------------------------------------------------------------

    @Test
    void add_nullSample_throws() {
        assertThrows(NullPointerException.class, () -> window.add(null));
    }

    @Test
    void add_singleSample_sizeIsOne() {
        window.add(sample(1.0f, 1000));
        assertEquals(1, window.size());
        assertFalse(window.isEmpty());
    }

    @Test
    void add_fillsToCapacity_sizeEqualsCapacity() {
        for (int i = 0; i < 5; i++) {
            window.add(sample(i, i * 1000));
        }
        assertEquals(5, window.size());
    }

    @Test
    void add_overCapacity_oldestEvicted() {
        // Fill window with values 0..4
        for (int i = 0; i < 5; i++) {
            window.add(sample(i, 0));
        }
        // Add a 6th element – the oldest (accel=0) should be gone
        window.add(sample(10.0f, 0));

        assertEquals(5, window.size());

        // Average should now exclude 0.0 and include 10.0
        // values: 1, 2, 3, 4, 10 → avg = 4.0
        OptionalDouble avg = window.accelMovingAverage();
        assertTrue(avg.isPresent());
        assertEquals(4.0, avg.getAsDouble(), 0.001);
    }

    // ------------------------------------------------------------------
    // Moving averages
    // ------------------------------------------------------------------

    @Test
    void accelMovingAverage_emptyWindow_isEmpty() {
        assertTrue(window.accelMovingAverage().isEmpty());
    }

    @Test
    void tachMovingAverage_emptyWindow_isEmpty() {
        assertTrue(window.tachMovingAverage().isEmpty());
    }

    @Test
    void accelMovingAverage_singleSample_returnsThatValue() {
        window.add(sample(3.5f, 12000));
        OptionalDouble avg = window.accelMovingAverage();
        assertTrue(avg.isPresent());
        assertEquals(3.5, avg.getAsDouble(), 0.001);
    }

    @Test
    void tachMovingAverage_multipleSamples_correctMean() {
        window.add(sample(0.0f, 10000));
        window.add(sample(0.0f, 20000));
        OptionalDouble avg = window.tachMovingAverage();
        assertTrue(avg.isPresent());
        assertEquals(15000.0, avg.getAsDouble(), 0.001);
    }

    @Test
    void movingAverages_fullWindow_usesAllSamples() {
        for (int i = 1; i <= 5; i++) {
            window.add(sample(i * 2.0f, i * 1000));
        }
        // accel: 2,4,6,8,10 → avg=6
        // tach: 1000..5000 → avg=3000
        assertEquals(6.0,    window.accelMovingAverage().getAsDouble(), 0.001);
        assertEquals(3000.0, window.tachMovingAverage().getAsDouble(), 0.001);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static SensorSample sample(float accel, int tach) {
        return new SensorSample(accel, tach, true);
    }
}
