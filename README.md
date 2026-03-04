# HUMS DAU — Health Usage Monitoring System Data Acquisition Unit

A Java 17 implementation of an avionics Health Usage Monitoring System (HUMS) Data
Acquisition Unit component, written to DO-178C design principles with full JPMS
modularisation, FLS runtime configuration, predictive MTBF maintenance logic, and a
complete JUnit 5 / JaCoCo test suite wired into a GitHub Actions CI pipeline.

---

## System Description

The DAU component runs inside a 100 Hz real-time control loop.  Each cycle it:

1. Optionally processes a Field Loadable Software (FLS) configuration payload.
2. Validates the incoming sensor sample against physical limits.
3. Adds admissible samples to a bounded 100-sample sliding window.
4. Computes moving averages via the Java Stream API.
5. Evaluates the MTBF degradation model.
6. Returns exactly one `HealthPhase`: `NOMINAL`, `WARNING`, `MAINTENANCE_REQUIRED`, `FAULT`, or `INVALID_INPUT`.

---

## JPMS Module Architecture

```
hums_dau/
├── hums.sensor   – SensorSample, SlidingWindow, SensorSampleValidator,
│                   HealthPhase, RequirementTrace annotation
├── hums.fls      – HumsConfig (immutable), FlsLoader (CRC32 + JSON parsing)
│                   requires: hums.sensor
└── hums.core     – HumsDauComponent (stateful entry point),
                    HumsEvaluator (phase logic), ReliabilityCalculator (λ / MTBF)
                    requires: hums.sensor, hums.fls
```

Dependency flow is strictly one-way (`core → fls → sensor`), preventing any circular
module dependencies and making each layer independently testable.

---

## FLS Loading and Fallback Mechanism

### Payload Structure (REQ-HUMS-006)

```
 Byte 0-3  : CRC32 checksum of the JSON body, big-endian unsigned 32-bit integer
 Byte 4-N  : UTF-8 encoded JSON object
```

### Accepted JSON Keys

| Key                    | Default     | Unit             |
|------------------------|-------------|------------------|
| `accelNominalThreshold`| `5.0`       | g                |
| `tachNominalThreshold` | `18000`     | rpm              |
| `nominalFailureRate`   | `0.001`     | failures / hour  |
| `sensitivityK`         | `0.5`       | dimensionless    |

Any subset of keys may be present; absent keys inherit the current active value.

### Validation Steps

1. Null / too-short payload check (minimum 6 bytes).
2. CRC32 recomputed over the JSON portion (bytes 4-N) and compared with bytes 0-3.
3. JSON parsed with hand-written regex (no external dependencies).
4. Field values validated by the `HumsConfig` compact constructor (all must be positive).

### Fallback (REQ-HUMS-007)

On **any** failure the method returns the `fallback` reference unchanged.  The
real-time loop is never interrupted; no exception propagates to the caller.

---

## Reliability / MTBF Calculation

### Failure Rate Escalation (REQ-HUMS-004)

```
λ = λ₀ · (1 + k · ln(1 + n))
```

| Symbol | Meaning                                               |
|--------|-------------------------------------------------------|
| λ₀     | Nominal failure rate (default `0.001` failures/hour)  |
| k      | Sensitivity factor (default `0.5`)                    |
| n      | Consecutive exceedance cycles (minimum 5 to trigger)  |

The exceedance counter increments when:

* `|accel_avg| > accelNominalThreshold × 1.20`, **OR**
* `tach_avg  > tachNominalThreshold × 1.15`

for the current cycle.  It resets to zero the moment neither condition is true.
`INVALID_INPUT` cycles are ignored — they neither increment nor reset the counter.

### MTBF

```
MTBF = 1 / λ   (hours)
```

When `MTBF < 500 hours`, `MAINTENANCE_REQUIRED` is raised (REQ-HUMS-005).

### Health Phase Priority (REQ-HUMS-008)

```
FAULT  >  INVALID_INPUT  >  MAINTENANCE_REQUIRED  >  WARNING  >  NOMINAL
```

`FAULT` short-circuits all other evaluation and suspends MTBF calculations.

---

## Building

Requires **Java 17** and **Maven 3.9+**.

```bash
# Compile all modules
mvn compile

# Run all tests
mvn test

# Full verify (tests + JaCoCo coverage check ≥ 85 %)
mvn verify
```

---

## Running Tests

```bash
# All tests across all modules
mvn test

# Single module
mvn test -pl hums.core

# Verbose output
mvn test -pl hums.core -Dsurefire.useFile=false
```

---

## Measuring Performance

The performance gate is embedded in `HumsDauComponentTest`:

```
hums.core/src/test/java/hums/core/HumsDauComponentTest.java
  → performance_tenThousandUpdates_underOneFiftyMs()
```

Protocol:
* 2 000-cycle JIT warm-up.
* 10 000 measured `update()` calls.
* Timing via `System.nanoTime()` in a single-threaded environment.
* Assertion: elapsed time < 150 000 000 ns (150 ms).

The measured time is printed to standard output:

```
Performance: 10 000 updates completed in X.XX ms
```

---

## Coverage Report

After `mvn verify` the HTML JaCoCo report is generated at:

```
hums.sensor/target/site/jacoco/index.html
hums.fls/target/site/jacoco/index.html
hums.core/target/site/jacoco/index.html
```

The build fails if any module's **Line Coverage** drops below **85 %**.

---

## CI/CD

GitHub Actions workflow: `.github/workflows/build.yml`

Pipeline steps on every push and pull request:

1. **Compile** — zero-error compilation required.
2. **Test** — all JUnit 5 tests must pass.
3. **Coverage** — JaCoCo line coverage ≥ 85 % per module.
4. **Performance** — embedded in the test suite above.
5. **Fail fast** — pipeline stops immediately on any failure.

---

## Requirements Traceability

All critical classes and methods are annotated with `@RequirementTrace(id = {...})`.
The annotation is `@Retention(RUNTIME)`, so it can be discovered reflectively by a
DOORS export tool or a custom Maven plugin to generate a requirements matrix.

| Requirement    | Primary Location(s)                                      |
|----------------|----------------------------------------------------------|
| REQ-HUMS-001   | `SlidingWindow`, `HumsDauComponent.update()`             |
| REQ-HUMS-002   | `SensorSampleValidator`, `HumsDauComponent.update()`     |
| REQ-HUMS-003   | `HumsDauComponent.update()`, `HumsEvaluator.evaluate()`  |
| REQ-HUMS-004   | `ReliabilityCalculator`, `HumsEvaluator`, `HumsDauComponent` |
| REQ-HUMS-005   | `ReliabilityCalculator.isBelowCriticalMtbf()`            |
| REQ-HUMS-006   | `FlsLoader.load()`                                       |
| REQ-HUMS-007   | `FlsLoader.load()` (fallback path)                       |
| REQ-HUMS-008   | `HumsEvaluator.evaluate()`, `HealthPhase` ordinal order  |
| REQ-HUMS-009   | `HumsEvaluator.isAccelMinorExceedance/isTachMinorExceedance` |
| REQ-HUMS-010   | `HumsConfig.DEFAULT`, `HumsDauComponent()` constructor   |
