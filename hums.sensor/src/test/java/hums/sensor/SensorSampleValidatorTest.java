package hums.sensor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SensorSampleValidator}.
 *
 * Covers physical-range boundaries (on, inside, outside) and the distinction
 * between admissibility (health flag) and physical validity.
 */
class SensorSampleValidatorTest {

    // ------------------------------------------------------------------
    // isPhysicallyValid
    // ------------------------------------------------------------------

    @Test
    void isPhysicallyValid_nullSample_returnsFalse() {
        assertFalse(SensorSampleValidator.isPhysicallyValid(null));
    }

    @Test
    void isPhysicallyValid_nominalValues_returnsTrue() {
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(3.0f, 12000, true)));
    }

    @Test
    void isPhysicallyValid_accelAtMinBoundary_returnsTrue() {
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(-20.0f, 5000, true)));
    }

    @Test
    void isPhysicallyValid_accelAtMaxBoundary_returnsTrue() {
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(20.0f, 5000, true)));
    }

    @Test
    void isPhysicallyValid_accelBelowMin_returnsFalse() {
        assertFalse(SensorSampleValidator.isPhysicallyValid(new SensorSample(-20.1f, 5000, true)));
    }

    @Test
    void isPhysicallyValid_accelAboveMax_returnsFalse() {
        assertFalse(SensorSampleValidator.isPhysicallyValid(new SensorSample(20.1f, 5000, true)));
    }

    @Test
    void isPhysicallyValid_tachAtZero_returnsTrue() {
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(0.0f, 0, true)));
    }

    @Test
    void isPhysicallyValid_tachAtMax_returnsTrue() {
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(0.0f, 25000, true)));
    }

    @Test
    void isPhysicallyValid_tachAboveMax_returnsFalse() {
        assertFalse(SensorSampleValidator.isPhysicallyValid(new SensorSample(0.0f, 25001, true)));
    }

    @Test
    void isPhysicallyValid_tachNegative_returnsFalse() {
        assertFalse(SensorSampleValidator.isPhysicallyValid(new SensorSample(0.0f, -1, true)));
    }

    @Test
    void isPhysicallyValid_sensorHealthFalse_doesNotAffectRange() {
        // sensorHealthOk=false is NOT a physical range violation per REQ-HUMS-002
        assertTrue(SensorSampleValidator.isPhysicallyValid(new SensorSample(3.0f, 12000, false)));
    }

    // ------------------------------------------------------------------
    // isAdmissible
    // ------------------------------------------------------------------

    @Test
    void isAdmissible_validRangeAndHealthTrue_returnsTrue() {
        assertTrue(SensorSampleValidator.isAdmissible(new SensorSample(3.0f, 12000, true)));
    }

    @Test
    void isAdmissible_validRangeButHealthFalse_returnsFalse() {
        assertFalse(SensorSampleValidator.isAdmissible(new SensorSample(3.0f, 12000, false)));
    }

    @Test
    void isAdmissible_outOfRangeAndHealthTrue_returnsFalse() {
        assertFalse(SensorSampleValidator.isAdmissible(new SensorSample(99.0f, 12000, true)));
    }

    @Test
    void isAdmissible_nullSample_returnsFalse() {
        assertFalse(SensorSampleValidator.isAdmissible(null));
    }

    // ------------------------------------------------------------------
    // HealthPhase enum priority ordering (bonus – keeps HealthPhase covered)
    // ------------------------------------------------------------------

    @Test
    void healthPhase_faultIsHigherPriorityThanAll() {
        for (HealthPhase other : HealthPhase.values()) {
            if (other != HealthPhase.FAULT) {
                assertTrue(HealthPhase.FAULT.isHigherPriorityThan(other),
                        "FAULT should beat " + other);
            }
        }
    }

    @Test
    void healthPhase_nominalIsLowestPriority() {
        for (HealthPhase other : HealthPhase.values()) {
            if (other != HealthPhase.NOMINAL) {
                assertFalse(HealthPhase.NOMINAL.isHigherPriorityThan(other),
                        "NOMINAL should NOT beat " + other);
            }
        }
    }
}
