package hums.core;

import hums.sensor.RequirementTrace;

@RequirementTrace(
    id = {"REQ-HUMS-004", "REQ-HUMS-005"},
    rationale = "Implements the failure-rate escalation formula and MTBF derivation."
)
public final class ReliabilityCalculator {

    public static final int MIN_EXCEEDANCE_CYCLES = 5;

    public static final double MTBF_CRITICAL_HOURS = 500.0;

    private ReliabilityCalculator() { /* utility class */ }

    @RequirementTrace(
        id = {"REQ-HUMS-004"},
        rationale = "λ = λ₀ · (1 + k · ln(1 + n)), applied only when n ≥ 5."
    )
    public static double calculateFailureRate(double lambda0, double k, int consecutiveExceedances) {
        if (consecutiveExceedances < MIN_EXCEEDANCE_CYCLES) {
            return lambda0;
        }
        return lambda0 * (1.0 + k * Math.log1p(consecutiveExceedances));
    }

    @RequirementTrace(
        id = {"REQ-HUMS-005"},
        rationale = "MTBF = 1 / λ; guarded against division-by-zero."
    )
    public static double calculateMtbf(double lambda) {
        if (lambda <= 0.0) {
            throw new ArithmeticException(
                    "Failure rate λ must be positive to compute MTBF, got: " + lambda);
        }
        return 1.0 / lambda;
    }

    @RequirementTrace(
        id = {"REQ-HUMS-005"},
        rationale = "Threshold comparison that triggers MAINTENANCE_REQUIRED."
    )
    public static boolean isBelowCriticalMtbf(double mtbf) {
        return mtbf < MTBF_CRITICAL_HOURS;
    }
}
