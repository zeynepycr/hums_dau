package hums.fls;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FlsLoader}.
 *
 * Covers:
 * <ul>
 *   <li>Nominal: valid payload updates all four fields.</li>
 *   <li>Nominal: partial payload inherits fallback values.</li>
 *   <li>Robustness: null payload → fallback.</li>
 *   <li>Robustness: too-short payload → fallback.</li>
 *   <li>Robustness: wrong CRC → fallback.</li>
 *   <li>Robustness: invalid field value (negative threshold) → fallback.</li>
 *   <li>Robustness: empty JSON object → all fallback values.</li>
 * </ul>
 */
class FlsLoaderTest {

    private static final HumsConfig FALLBACK = HumsConfig.DEFAULT;

    // ------------------------------------------------------------------
    // Nominal tests
    // ------------------------------------------------------------------

    @Test
    void load_validPayloadAllFields_updatesConfig() {
        String json = """
                {
                  "accelNominalThreshold": 7.5,
                  "tachNominalThreshold": 20000,
                  "nominalFailureRate": 0.002,
                  "sensitivityK": 0.8
                }
                """;
        byte[] payload = buildPayload(json);

        HumsConfig result = FlsLoader.load(payload, FALLBACK);

        assertEquals(7.5,    result.accelNominalThreshold(), 1e-9);
        assertEquals(20000,  result.tachNominalThreshold(), 1e-9);
        assertEquals(0.002,  result.nominalFailureRate(), 1e-9);
        assertEquals(0.8,    result.sensitivityK(), 1e-9);
    }

    @Test
    void load_validPayloadPartialFields_missingFieldsRetainFallback() {
        String json = "{\"accelNominalThreshold\": 6.0}";
        byte[] payload = buildPayload(json);

        HumsConfig result = FlsLoader.load(payload, FALLBACK);

        assertEquals(6.0,                           result.accelNominalThreshold(), 1e-9);
        assertEquals(FALLBACK.tachNominalThreshold(), result.tachNominalThreshold(), 1e-9);
        assertEquals(FALLBACK.nominalFailureRate(),   result.nominalFailureRate(), 1e-9);
        assertEquals(FALLBACK.sensitivityK(),         result.sensitivityK(), 1e-9);
    }

    @Test
    void load_emptyJsonObject_allFieldsRetainFallback() {
        byte[] payload = buildPayload("{}");
        HumsConfig result = FlsLoader.load(payload, FALLBACK);
        assertEquals(FALLBACK, result);
    }

    // ------------------------------------------------------------------
    // Robustness (rainy-day) tests
    // ------------------------------------------------------------------

    @Test
    void load_nullPayload_returnsFallback() {
        HumsConfig result = FlsLoader.load(null, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_payloadTooShort_returnsFallback() {
        byte[] tinyPayload = new byte[3];
        HumsConfig result = FlsLoader.load(tinyPayload, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_wrongCrc_returnsFallback() {
        String json = "{\"accelNominalThreshold\": 9.0}";
        byte[] payload = buildPayload(json);

        // Corrupt the CRC bytes
        payload[0] ^= 0xFF;

        HumsConfig result = FlsLoader.load(payload, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_negativeThresholdInJson_returnsFallback() {
        // accelNominalThreshold must be positive; -1 should trigger fallback
        String json = "{\"accelNominalThreshold\": -1.0}";
        byte[] payload = buildPayload(json);

        HumsConfig result = FlsLoader.load(payload, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_zeroNominalFailureRate_returnsFallback() {
        String json = "{\"nominalFailureRate\": 0.0}";
        byte[] payload = buildPayload(json);

        HumsConfig result = FlsLoader.load(payload, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_negativeSensitivityK_returnsFallback() {
        String json = "{\"sensitivityK\": -0.1}";
        byte[] payload = buildPayload(json);

        HumsConfig result = FlsLoader.load(payload, FALLBACK);
        assertSame(FALLBACK, result);
    }

    @Test
    void load_nullFallback_throwsNullPointerException() {
        Throwable exception = assertThrows(NullPointerException.class, () -> {
            FlsLoader.load(null, null);
        });
        assertNotNull(exception);
    }

    @Test
    void load_exactlyMinLength_doesNotCrash() {
        // 4-byte CRC + 2-byte "{}" = 6 bytes minimum
        byte[] payload = buildPayload("{}");
        assertEquals(6, payload.length);
        assertNotNull(FlsLoader.load(payload, FALLBACK));
    }

    // ------------------------------------------------------------------
    // HumsConfig validation (companion tests)
    // ------------------------------------------------------------------

    @Test
    void humsConfig_negativeAccelThreshold_throws() {
        Throwable exception = assertThrows(IllegalArgumentException.class,
                () -> new HumsConfig(-1, 18000, 0.001, 0.5));
        assertNotNull(exception);
    }

    @Test
    void humsConfig_zeroTachThreshold_throws() {
        Throwable exception = assertThrows(IllegalArgumentException.class,
                () -> new HumsConfig(5.0, 0, 0.001, 0.5));
        assertNotNull(exception);
    }

    @Test
    void humsConfig_negativeFailureRate_throws() {
        Throwable exception = assertThrows(IllegalArgumentException.class,
                () -> new HumsConfig(5.0, 18000, -0.001, 0.5));
        assertNotNull(exception);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Builds a well-formed FLS payload: 4-byte big-endian CRC32 followed by
     * the UTF-8 JSON bytes.
     */
    static byte[] buildPayload(String json) {
        byte[] jsonBytes = json.getBytes(StandardCharsets.UTF_8);
        CRC32 crc32 = new CRC32();
        crc32.update(jsonBytes);
        long crcValue = crc32.getValue();

        ByteBuffer buf = ByteBuffer.allocate(4 + jsonBytes.length);
        buf.putInt((int) crcValue);   // big-endian by default in ByteBuffer
        buf.put(jsonBytes);
        return buf.array();
    }
}
