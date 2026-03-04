package hums.sensor;

/**
 * Enumeration of all possible health phase outputs produced by the HUMS DAU component.
 *
 * <p>The ordinal values intentionally reflect the priority order defined in REQ-HUMS-008
 * so that callers can compare phases with {@link #isHigherPriorityThan(HealthPhase)}.
 * Higher ordinal → higher priority.</p>
 *
 * <pre>
 * Priority (highest → lowest):
 *   FAULT > INVALID_INPUT > MAINTENANCE_REQUIRED > WARNING > NOMINAL
 * </pre>
 */
@RequirementTrace(
    id = {"REQ-HUMS-008"},
    rationale = "Defines the strict priority order FAULT > INVALID_INPUT > "
              + "MAINTENANCE_REQUIRED > WARNING > NOMINAL."
)
public enum HealthPhase {

    /** All sensors operating within normal bounds; MTBF is healthy. */
    NOMINAL,

    /** Moving averages exceed nominal thresholds; MTBF still above critical level. */
    WARNING,

    /** MTBF has dropped below the critical threshold of 500 hours. */
    MAINTENANCE_REQUIRED,

    /**
     * The received sample was outside physical range; evaluation for the current
     * cycle is skipped.  This is NOT caused by {@code sensorHealthOk == false}.
     */
    INVALID_INPUT,

    /**
     * Hardware fault detected ({@code sensorHealthOk == false}); MTBF calculations
     * are suspended until the fault clears.
     */
    FAULT;

    /**
     * Returns {@code true} when {@code this} phase has a higher priority than
     * {@code other}, based on the ordinal ordering defined in REQ-HUMS-008.
     *
     * @param other phase to compare against; must not be null
     */
    public boolean isHigherPriorityThan(HealthPhase other) {
        return this.ordinal() > other.ordinal();
    }
}
