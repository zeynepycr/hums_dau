package hums.core;

import hums.fls.HumsConfig;
import hums.sensor.HealthPhase;
import hums.sensor.RequirementTrace;


@RequirementTrace(
    id = {"REQ-HUMS-003", "REQ-HUMS-004", "REQ-HUMS-005", "REQ-HUMS-008", "REQ-HUMS-009"},
    rationale = "Central location for all health-phase transition logic and priority ordering."
)
public final class HumsEvaluator {

    private HumsEvaluator() { /* utility class */ }

    @RequirementTrace(id = {"REQ-HUMS-004"})
    public static boolean isAccelMajorExceedance(double accelAvg, HumsConfig cfg) {
        return Math.abs(accelAvg) > cfg.accelNominalThreshold() * 1.20;
    }

    @RequirementTrace(id = {"REQ-HUMS-004"})
    public static boolean isTachMajorExceedance(double tachAvg, HumsConfig cfg) {
        return tachAvg > cfg.tachNominalThreshold() * 1.15;
    }

    @RequirementTrace(id = {"REQ-HUMS-004"})
    public static boolean isAnyMajorExceedance(double accelAvg, double tachAvg, HumsConfig cfg) {
        return isAccelMajorExceedance(accelAvg, cfg) || isTachMajorExceedance(tachAvg, cfg);
    }

    @RequirementTrace(id = {"REQ-HUMS-009"})
    public static boolean isAccelMinorExceedance(double accelAvg, HumsConfig cfg) {
        return Math.abs(accelAvg) > cfg.accelNominalThreshold() * 1.10;
    }

    @RequirementTrace(id = {"REQ-HUMS-009"})
    public static boolean isTachMinorExceedance(double tachAvg, HumsConfig cfg) {
        return tachAvg > cfg.tachNominalThreshold() * 1.08;
    }

    @RequirementTrace(
        id = {"REQ-HUMS-003", "REQ-HUMS-005", "REQ-HUMS-008", "REQ-HUMS-009"},
        rationale = "Strict priority evaluation: FAULT > INVALID_INPUT > "
                  + "MAINTENANCE_REQUIRED > WARNING > NOMINAL."
    )
    public static HealthPhase evaluate(
            boolean faultActive,
            boolean invalidInput,
            double  accelAvg,
            double  tachAvg,
            int     consecutiveExceedances,
            HumsConfig cfg) {

        if (faultActive) {
            return HealthPhase.FAULT;
        }

        if (invalidInput) {
            return HealthPhase.INVALID_INPUT;
        }

        double lambda = ReliabilityCalculator.calculateFailureRate(
                cfg.nominalFailureRate(), cfg.sensitivityK(), consecutiveExceedances);
        double mtbf = ReliabilityCalculator.calculateMtbf(lambda);

        if (ReliabilityCalculator.isBelowCriticalMtbf(mtbf)) {
            return HealthPhase.MAINTENANCE_REQUIRED;
        }

        if (isAccelMinorExceedance(accelAvg, cfg) || isTachMinorExceedance(tachAvg, cfg)) {
            return HealthPhase.WARNING;
        }

        return HealthPhase.NOMINAL;
    }
}
