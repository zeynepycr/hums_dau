package hums.sensor;

/**
 * Immutable value object representing one raw sensor acquisition sample.
 *
 * <p>Physical validity is enforced by {@link SensorSampleValidator}; this record
 * carries only the raw data without any interpretation.</p>
 */
@RequirementTrace(
    id = {"REQ-HUMS-001", "REQ-HUMS-002"},
    rationale = "Carrier for the three input parameters described in the system inputs table."
)
public record SensorSample(float accelGForce, int tachRpm, boolean sensorHealthOk) {

    /** Lower bound for accelerometer g-force readings (inclusive). */
    public static final float ACCEL_MIN = -20.0f;

    /** Upper bound for accelerometer g-force readings (inclusive). */
    public static final float ACCEL_MAX = 20.0f;

    /** Lower bound for tachometer RPM readings (inclusive). */
    public static final int TACH_MIN = 0;

    /** Upper bound for tachometer RPM readings (inclusive). */
    public static final int TACH_MAX = 25_000;
}
