package hums.fls;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * Validates and deserialises a Field Loadable Software (FLS) configuration payload.
 *
 * <h2>Payload Structure (REQ-HUMS-006)</h2>
 * <pre>
 *  Bytes 0-3  : CRC32 checksum of the JSON portion, big-endian unsigned 32-bit integer
 *  Bytes 4-N  : UTF-8 encoded JSON object
 * </pre>
 *
 * <p>Parsing is intentionally done with hand-written regex rather than an external
 * JSON library so that the module has zero external runtime dependencies, as required
 * by the specification.  The accepted JSON keys are:</p>
 * <ul>
 *   <li>{@code accelNominalThreshold}</li>
 *   <li>{@code tachNominalThreshold}</li>
 *   <li>{@code nominalFailureRate}</li>
 *   <li>{@code sensitivityK}</li>
 * </ul>
 *
 * <p>Any subset of keys may be present; missing keys fall back to the corresponding
 * values from the supplied {@code fallback} configuration.</p>
 */
public final class FlsLoader {

    private static final Logger LOG = Logger.getLogger(FlsLoader.class.getName());

    /** Minimum payload: 4 bytes CRC + at least 2 bytes for '{}'. */
    private static final int MIN_PAYLOAD_LENGTH = 6;

    // Regex patterns for each numeric JSON field.
    private static final Pattern P_ACCEL  = numericPattern("accelNominalThreshold");
    private static final Pattern P_TACH   = numericPattern("tachNominalThreshold");
    private static final Pattern P_LAMBDA = numericPattern("nominalFailureRate");
    private static final Pattern P_K      = numericPattern("sensitivityK");

    private FlsLoader() { /* utility class */ }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Attempts to parse {@code payload} into a {@link HumsConfig}.
     *
     * <p>On <em>any</em> failure (null payload, too short, bad CRC, malformed JSON,
     * illegal field values) the method logs the reason at WARNING level and returns
     * {@code fallback} unchanged — the real-time loop is never interrupted.</p>
     *
     * @param payload  raw bytes received from the avionics data bus; may be null
     * @param fallback last known valid configuration; must not be null
     * @return the new configuration if validation succeeds, otherwise {@code fallback}
     */
    public static HumsConfig load(byte[] payload, HumsConfig fallback) {
        if (fallback == null) {
            throw new NullPointerException("fallback must not be null");
        }
        if (payload == null) {
            LOG.warning("FLS: payload is null – retaining previous configuration.");
            return fallback;
        }
        if (payload.length < MIN_PAYLOAD_LENGTH) {
            LOG.warning(String.format("FLS: payload too short (%d bytes) – retaining previous configuration.", payload.length));
            return fallback;
        }

        // Extract the stored CRC32 from the first 4 bytes (big-endian).
        long storedCrc = ByteBuffer.wrap(payload, 0, 4).getInt() & 0xFFFFFFFFL;

        // The JSON region starts at byte 4.
        byte[] jsonBytes = new byte[payload.length - 4];
        System.arraycopy(payload, 4, jsonBytes, 0, jsonBytes.length);

        // Compute the CRC32 over the JSON portion.
        CRC32 crc32 = new CRC32();
        crc32.update(jsonBytes);
        long computedCrc = crc32.getValue();

        if (storedCrc != computedCrc) {
            LOG.warning(String.format(
                    "FLS: CRC32 mismatch (stored=0x%08X, computed=0x%08X) – retaining previous configuration.",
                    storedCrc, computedCrc));
            return fallback;
        }

        String json = new String(jsonBytes, StandardCharsets.UTF_8);
        return parseJson(json, fallback);
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Parses a minimal JSON object and builds a {@link HumsConfig}, substituting
     * missing fields from {@code fallback}.
     */
    private static HumsConfig parseJson(String json, HumsConfig fallback) {
        try {
            double accel  = extractDouble(P_ACCEL,  json, fallback.accelNominalThreshold());
            double tach   = extractDouble(P_TACH,   json, fallback.tachNominalThreshold());
            double lambda = extractDouble(P_LAMBDA, json, fallback.nominalFailureRate());
            double k      = extractDouble(P_K,      json, fallback.sensitivityK());

            HumsConfig updated = new HumsConfig(accel, tach, lambda, k);
            LOG.info("FLS: configuration updated successfully.");
            return updated;

        } catch (IllegalArgumentException ex) {
            LOG.log(Level.WARNING,
                    "FLS: JSON field parsing failed – retaining previous configuration.", ex);
            return fallback;
        }
    }

    /**
     * Extracts a double value for the given compiled pattern from JSON text.
     * Returns {@code defaultValue} when the key is absent.
     *
     * @throws NumberFormatException when the captured text cannot be parsed as a double
     */
    private static double extractDouble(Pattern pattern, String json, double defaultValue) {
        Matcher m = pattern.matcher(json);
        if (m.find()) {
            return Double.parseDouble(m.group(1));
        }
        return defaultValue;
    }

    /** Builds a regex that matches {@code "key" : <number>} in lenient JSON. */
    private static Pattern numericPattern(String key) {
        // Allows optional whitespace around the colon and supports
        // integer, decimal, and scientific notation values.
        return Pattern.compile(
                "\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)"
        );
    }
}
