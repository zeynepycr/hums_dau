package hums.core;

import hums.fls.HumsConfig;
import hums.sensor.HealthPhase;
import hums.sensor.SensorSample;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HumsDauComponentTest {

    private HumsDauComponent dau;

    private static final SensorSample NOMINAL_SAMPLE  = new SensorSample(3.0f, 12000, true);
    private static final SensorSample FAULT_SAMPLE    = new SensorSample(3.0f, 12000, false);
    private static final SensorSample INVALID_SAMPLE  = new SensorSample(99.0f, 12000, true);

    @BeforeEach
    @SuppressWarnings("unused")
    void setUp() {
        dau = new HumsDauComponent();
    }

    @Test
    void nominal_singleValidSample_returnsNominal() {
        HealthPhase phase = dau.update(NOMINAL_SAMPLE, null);
        assertEquals(HealthPhase.NOMINAL, phase);
    }

    @Test
    void nominal_hundredValidSamples_windowFull_returnsNominal() {
        HealthPhase last = HealthPhase.NOMINAL;
        for (int i = 0; i < 100; i++) {
            last = dau.update(NOMINAL_SAMPLE, null);
        }
        assertEquals(HealthPhase.NOMINAL, last);
        assertEquals(100, dau.getWindowSize());
    }

    @Test
    void warning_accelExceeds10Percent_returnsWarning() {
        SensorSample warnSample = new SensorSample(5.6f, 12000, true);
        HealthPhase phase = dau.update(warnSample, null);
        assertEquals(HealthPhase.WARNING, phase);
    }

    @Test
    void warning_tachExceeds8Percent_returnsWarning() {
        SensorSample warnSample = new SensorSample(1.0f, 19500, true);
        HealthPhase phase = dau.update(warnSample, null);
        assertEquals(HealthPhase.WARNING, phase);
    }

    @Test
    void maintenanceRequired_after5ConsecutiveExceedances_mtbfDropsBelow500() {

        SensorSample highSample = new SensorSample(6.5f, 21000, true);

        HealthPhase last = HealthPhase.NOMINAL;
        for (int i = 0; i < 10; i++) {
            last = dau.update(highSample, null);
        }
        assertEquals(HealthPhase.MAINTENANCE_REQUIRED, last);
    }

    @Test
    void exceedanceCounter_resetsToZero_whenConditionClears() {
        SensorSample highSample = new SensorSample(6.5f, 21000, true);
        for (int i = 0; i < 4; i++) {
            dau.update(highSample, null);
        }
        assertTrue(dau.getConsecutiveExceedances() > 0);

        dau.update(NOMINAL_SAMPLE, null);
        assertEquals(0, dau.getConsecutiveExceedances());
    }

    @Test
    void windowSize_growsWithValidSamples() {
        assertEquals(0, dau.getWindowSize());
        dau.update(NOMINAL_SAMPLE, null);
        assertEquals(1, dau.getWindowSize());
        dau.update(NOMINAL_SAMPLE, null);
        assertEquals(2, dau.getWindowSize());
    }

    @Test
    void robustness_nullSample_returnsInvalidInput() {
        HealthPhase phase = dau.update(null, null);
        assertEquals(HealthPhase.INVALID_INPUT, phase);
    }

    @Test
    void robustness_nullSampleDoesNotChangeWindowSize() {
        dau.update(NOMINAL_SAMPLE, null);
        int sizeBefore = dau.getWindowSize();

        dau.update(null, null);
        assertEquals(sizeBefore, dau.getWindowSize());
    }

    @Test
    void robustness_physicallyInvalidSample_returnsInvalidInput() {
        HealthPhase phase = dau.update(INVALID_SAMPLE, null);
        assertEquals(HealthPhase.INVALID_INPUT, phase);
    }

    @Test
    void robustness_invalidInputDoesNotIncrementExceedanceCounter() {
        SensorSample highSample = new SensorSample(6.5f, 21000, true);
        for (int i = 0; i < 4; i++) {
            dau.update(highSample, null);
        }
        int counterBeforeInvalid = dau.getConsecutiveExceedances();
        dau.update(INVALID_SAMPLE, null);  // INVALID_INPUT cycle
        assertEquals(counterBeforeInvalid, dau.getConsecutiveExceedances());
    }

    @Test
    void robustness_invalidInputDoesNotResetExceedanceCounter() {
        SensorSample highSample = new SensorSample(6.5f, 21000, true);
        for (int i = 0; i < 4; i++) {
            dau.update(highSample, null);
        }
        int before = dau.getConsecutiveExceedances();
        dau.update(INVALID_SAMPLE, null);
        assertEquals(before, dau.getConsecutiveExceedances());
    }

    @Test
    void robustness_corruptedFlsPayload_doesNotCrash_retainsPreviousConfig() {
        HumsConfig before = dau.getActiveConfig();
        byte[] garbage = {0x00, 0x01, 0x02, 0x03, 0x7B, 0x7D}; // bad CRC
        dau.update(NOMINAL_SAMPLE, garbage);
        assertEquals(before, dau.getActiveConfig());
    }

    @Test
    void robustness_nullFlsPayload_doesNotCrash() {
        assertDoesNotThrow(() -> dau.update(NOMINAL_SAMPLE, null));
    }

    @Test
    void faultInjection_sensorHealthFalse_returnsFault() {
        HealthPhase phase = dau.update(FAULT_SAMPLE, null);
        assertEquals(HealthPhase.FAULT, phase);
    }

    @Test
    void faultInjection_faultTakesPriorityOverInvalidInput() {
        SensorSample both = new SensorSample(99.0f, 12000, false);
        assertEquals(HealthPhase.FAULT, dau.update(both, null));
    }

    @Test
    void faultInjection_faultDoesNotAddToWindow() {
        dau.update(NOMINAL_SAMPLE, null);
        int sizeBefore = dau.getWindowSize();

        dau.update(FAULT_SAMPLE, null);
        assertEquals(sizeBefore, dau.getWindowSize());
    }

    @Test
    void faultInjection_faultDoesNotIncrementExceedanceCounter() {
        int before = dau.getConsecutiveExceedances();
        dau.update(FAULT_SAMPLE, null);
        assertEquals(before, dau.getConsecutiveExceedances());
    }

    @Test
    void faultInjection_recoveryAfterFault_returnsNominal() {
        dau.update(FAULT_SAMPLE, null);
        HealthPhase recovered = dau.update(NOMINAL_SAMPLE, null);
        assertEquals(HealthPhase.NOMINAL, recovered);
    }

    @Test
    void fls_validPayload_updatesThresholds() {
        String json = "{\"accelNominalThreshold\": 10.0, \"tachNominalThreshold\": 22000, "
                    + "\"nominalFailureRate\": 0.001, \"sensitivityK\": 0.5}";
        byte[] payload = buildPayload(json);

        dau.update(NOMINAL_SAMPLE, payload);

        assertEquals(10.0,  dau.getActiveConfig().accelNominalThreshold(), 1e-9);
        assertEquals(22000, dau.getActiveConfig().tachNominalThreshold(), 1e-9);
    }

    @Test
    void fls_afterThresholdIncrease_previousWarningSampleBecomesNominal() {

        SensorSample borderSample = new SensorSample(5.6f, 12000, true);

        assertEquals(HealthPhase.WARNING, dau.update(borderSample, null));

        String json = "{\"accelNominalThreshold\": 10.0, \"tachNominalThreshold\": 18000, "
                    + "\"nominalFailureRate\": 0.001, \"sensitivityK\": 0.5}";
        byte[] payload = buildPayload(json);

        HealthPhase afterUpdate = dau.update(borderSample, payload);
        assertEquals(HealthPhase.NOMINAL, afterUpdate);
    }

    private static byte[] buildPayload(String json) {
        byte[] jsonBytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.util.zip.CRC32 crc32 = new java.util.zip.CRC32();
        crc32.update(jsonBytes);
        java.nio.ByteBuffer buf = java.nio.ByteBuffer.allocate(4 + jsonBytes.length);
        buf.putInt((int) crc32.getValue());
        buf.put(jsonBytes);
        return buf.array();
    }

    @Test
    void performance_tenThousandUpdates_underOneFiftyMs() {
        final int WARMUP  = 2_000;
        final int MEASURE = 10_000;
        final long MAX_NS = 150_000_000L;

        HumsDauComponent target = new HumsDauComponent();

        for (int i = 0; i < WARMUP; i++) {
            target.update(NOMINAL_SAMPLE, null);
        }

        long start = System.nanoTime();
        for (int i = 0; i < MEASURE; i++) {
            target.update(NOMINAL_SAMPLE, null);
        }
        long elapsed = System.nanoTime() - start;

        System.out.printf("Performance: 10 000 updates completed in %.2f ms%n",
                elapsed / 1_000_000.0);

        assertTrue(elapsed < MAX_NS,
                String.format("Performance constraint violated: %.2f ms >= 150 ms",
                        elapsed / 1_000_000.0));
    }
}
