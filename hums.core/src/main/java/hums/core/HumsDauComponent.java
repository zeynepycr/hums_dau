package hums.core;

import java.util.OptionalDouble;

import hums.fls.FlsLoader;
import hums.fls.HumsConfig;
import hums.sensor.HealthPhase;
import hums.sensor.RequirementTrace;
import hums.sensor.SensorSample;
import hums.sensor.SensorSampleValidator;
import hums.sensor.SlidingWindow;

@RequirementTrace(
    id = {
        "REQ-HUMS-001", "REQ-HUMS-002", "REQ-HUMS-003", "REQ-HUMS-004",
        "REQ-HUMS-005", "REQ-HUMS-006", "REQ-HUMS-007", "REQ-HUMS-008",
        "REQ-HUMS-009", "REQ-HUMS-010"
    },
    rationale = "Top-level component that orchestrates all functional requirements."
)
public final class HumsDauComponent {

    private final SlidingWindow window;

    private int consecutiveExceedances = 0;

    private HumsConfig activeConfig;

    @RequirementTrace(id = {"REQ-HUMS-010"})
    public HumsDauComponent() {
        this.window       = new SlidingWindow(SlidingWindow.DEFAULT_CAPACITY);
        this.activeConfig = HumsConfig.DEFAULT;
    }

    @RequirementTrace(
        id = {
            "REQ-HUMS-001", "REQ-HUMS-002", "REQ-HUMS-003",
            "REQ-HUMS-004", "REQ-HUMS-006", "REQ-HUMS-007", "REQ-HUMS-008"
        },
        rationale = "Single-cycle update: FLS load → validation → window update → phase evaluation."
    )
    public HealthPhase update(SensorSample sample, byte[] configPayload) {

        if (configPayload != null) {
            activeConfig = FlsLoader.load(configPayload, activeConfig);
        }

        if (sample == null) {
            return HealthPhase.INVALID_INPUT;
        }

        if (!sample.sensorHealthOk()) {
            return HealthPhase.FAULT;
        }

        if (!SensorSampleValidator.isPhysicallyValid(sample)) {
            return HealthPhase.INVALID_INPUT;
        }

        window.add(sample);

        OptionalDouble accelOpt = window.accelMovingAverage();
        OptionalDouble tachOpt  = window.tachMovingAverage();

        if (accelOpt.isEmpty() || tachOpt.isEmpty()) {
            return HealthPhase.NOMINAL;
        }

        double accelAvg = accelOpt.getAsDouble();
        double tachAvg  = tachOpt.getAsDouble();

        if (HumsEvaluator.isAnyMajorExceedance(accelAvg, tachAvg, activeConfig)) {
            consecutiveExceedances++;
        } else {
            consecutiveExceedances = 0;
        }

        return HumsEvaluator.evaluate(
                false,
                false,               
                accelAvg,
                tachAvg,
                consecutiveExceedances,
                activeConfig
        );
    }


    public HumsConfig getActiveConfig() {
        return activeConfig;
    }

    public int getConsecutiveExceedances() {
        return consecutiveExceedances;
    }

    public int getWindowSize() {
        return window.size();
    }
}
