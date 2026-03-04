package hums.fls;

/**
 * Immutable snapshot of the HUMS DAU operational thresholds.
 *
 * <p>Instances are either the compile-time defaults or the result of a successfully
 * validated FLS payload.  Because this record is immutable the core loop can safely
 * read a reference without synchronisation – a new reference is only assigned after
 * full CRC validation.</p>
 */
public record HumsConfig(
        double accelNominalThreshold,
        double tachNominalThreshold,
        double nominalFailureRate,
        double sensitivityK
) {

    /**
     * Default configuration mandated by REQ-HUMS-010.
     *
     * <ul>
     *   <li>accelGForce nominal threshold : 5.0 g</li>
     *   <li>tachRpm nominal threshold     : 18 000 rpm</li>
     *   <li>nominal failure rate (λ₀)     : 0.001 failures/hour</li>
     *   <li>sensitivity factor k          : 0.5</li>
     * </ul>
     */
    public static final HumsConfig DEFAULT = new HumsConfig(5.0, 18_000.0, 0.001, 0.5);

    /**
     * Validates post-construction invariants so that a corrupted or adversarially
     * crafted JSON cannot inject non-positive thresholds or rates.
     */
    public HumsConfig {
        if (accelNominalThreshold <= 0) {
            throw new IllegalArgumentException(
                    "accelNominalThreshold must be positive, got: " + accelNominalThreshold);
        }
        if (tachNominalThreshold <= 0) {
            throw new IllegalArgumentException(
                    "tachNominalThreshold must be positive, got: " + tachNominalThreshold);
        }
        if (nominalFailureRate <= 0) {
            throw new IllegalArgumentException(
                    "nominalFailureRate must be positive, got: " + nominalFailureRate);
        }
        if (sensitivityK < 0) {
            throw new IllegalArgumentException(
                    "sensitivityK must be non-negative, got: " + sensitivityK);
        }
    }
}
