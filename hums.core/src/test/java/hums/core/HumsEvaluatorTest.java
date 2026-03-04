package hums.core;

import hums.fls.HumsConfig;
import hums.sensor.HealthPhase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;


class HumsEvaluatorTest {

    private static final HumsConfig CFG = HumsConfig.DEFAULT;
    private static final double ACCEL_SAFE = 3.0;
    private static final double TACH_SAFE  = 12000.0;

    @Test
    void evaluate_faultActive_returnsFaultRegardlessOfOthers() {
        HealthPhase p = HumsEvaluator.evaluate(true, true, 99.0, 99999, 999, CFG);
        assertEquals(HealthPhase.FAULT, p);
    }

    @Test
    void evaluate_invalidInput_returnsInvalidInput() {
        HealthPhase p = HumsEvaluator.evaluate(false, true, ACCEL_SAFE, TACH_SAFE, 0, CFG);
        assertEquals(HealthPhase.INVALID_INPUT, p);
    }

    @Test
    void evaluate_maintenanceRequired_triggersBeforeWarning() {
        HealthPhase p = HumsEvaluator.evaluate(false, false, ACCEL_SAFE, TACH_SAFE, 10, CFG);
        assertEquals(HealthPhase.MAINTENANCE_REQUIRED, p);
    }

    @Test
    void evaluate_warning_accelMinorExceedance() {
        HealthPhase p = HumsEvaluator.evaluate(false, false, 5.6, TACH_SAFE, 0, CFG);
        assertEquals(HealthPhase.WARNING, p);
    }

    @Test
    void evaluate_warning_tachMinorExceedance() {
        HealthPhase p = HumsEvaluator.evaluate(false, false, ACCEL_SAFE, 19500, 0, CFG);
        assertEquals(HealthPhase.WARNING, p);
    }

    @Test
    void evaluate_allClear_returnsNominal() {
        HealthPhase p = HumsEvaluator.evaluate(false, false, ACCEL_SAFE, TACH_SAFE, 0, CFG);
        assertEquals(HealthPhase.NOMINAL, p);
    }

    @Test
    void isAccelMajorExceedance_above20Percent_returnsTrue() {
        assertTrue(HumsEvaluator.isAccelMajorExceedance(6.1, CFG));
    }

    @Test
    void isAccelMajorExceedance_exactly20Percent_returnsFalse() {
        assertFalse(HumsEvaluator.isAccelMajorExceedance(6.0, CFG));
    }

    @Test
    void isTachMajorExceedance_above15Percent_returnsTrue() {
        assertTrue(HumsEvaluator.isTachMajorExceedance(20701, CFG));
    }

    @Test
    void isTachMajorExceedance_exactly15Percent_returnsFalse() {
        assertFalse(HumsEvaluator.isTachMajorExceedance(20700, CFG));
    }

    @Test
    void isAnyMajorExceedance_bothClear_returnsFalse() {
        assertFalse(HumsEvaluator.isAnyMajorExceedance(ACCEL_SAFE, TACH_SAFE, CFG));
    }

    @Test
    void isAnyMajorExceedance_onlyTachExceeds_returnsTrue() {
        assertTrue(HumsEvaluator.isAnyMajorExceedance(ACCEL_SAFE, 21000, CFG));
    }
}
