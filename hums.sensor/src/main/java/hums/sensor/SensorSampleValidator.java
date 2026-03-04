package hums.sensor;

/**
 * Stateless validator for raw {@link SensorSample} objects.
 *
 * <p>Separating validation from the data carrier keeps each class focused on a single
 * responsibility and makes the rules trivially unit-testable in isolation.</p>
 */
@RequirementTrace(
    id = {"REQ-HUMS-002"},
    rationale = "Centralises the physical-range checks so they are applied consistently "
              + "before any sample is admitted to the sliding window."
)
public final class SensorSampleValidator {

    private SensorSampleValidator() {
        // utility class – no instances
    }

    /**
     * Returns {@code true} when both physical ranges are satisfied.
     * Note: {@code sensorHealthOk == false} is NOT a range violation; it is handled
     * by the FAULT state logic in hums.core (REQ-HUMS-003).
     *
     * @param sample non-null sample to evaluate
     */
    @RequirementTrace(
        id = {"REQ-HUMS-002"},
        rationale = "Checks accel and tach against their defined physical ranges."
    )
    public static boolean isPhysicallyValid(SensorSample sample) {
        if (sample == null) {
            return false;
        }
        boolean accelOk = sample.accelGForce() >= SensorSample.ACCEL_MIN
                       && sample.accelGForce() <= SensorSample.ACCEL_MAX;
        boolean tachOk  = sample.tachRpm() >= SensorSample.TACH_MIN
                       && sample.tachRpm() <= SensorSample.TACH_MAX;
        return accelOk && tachOk;
    }

    /**
     * A sample is <em>admissible</em> to the sliding window only when it is both
     * physically valid AND the sensor health flag is true.
     *
     * @param sample non-null sample to evaluate
     */
    @RequirementTrace(
        id = {"REQ-HUMS-001"},
        rationale = "Only samples that are physically valid AND have sensorHealthOk=true "
                  + "are inserted into the sliding window."
    )
    public static boolean isAdmissible(SensorSample sample) {
        return isPhysicallyValid(sample) && sample.sensorHealthOk();
    }
}
