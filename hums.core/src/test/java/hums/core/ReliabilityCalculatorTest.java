package hums.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReliabilityCalculatorTest {

    private static final double LAMBDA0 = 0.001;
    private static final double K       = 0.5;

    @Test
    void failureRate_belowMinExceedances_returnsLambdaZero() {
        for (int n = 0; n < 5; n++) {
            assertEquals(LAMBDA0,
                    ReliabilityCalculator.calculateFailureRate(LAMBDA0, K, n),
                    1e-12,
                    "Expected λ₀ for n=" + n);
        }
    }

    @Test
    void failureRate_atMinExceedances_appliesFormula() {
        // λ = 0.001 * (1 + 0.5 * ln(1+5)) = 0.001 * (1 + 0.5 * ln(6))
        double expected = LAMBDA0 * (1.0 + K * Math.log1p(5));
        assertEquals(expected,
                ReliabilityCalculator.calculateFailureRate(LAMBDA0, K, 5),
                1e-12);
    }

    @Test
    void failureRate_highExceedances_increasesMonotonically() {
        double prev = LAMBDA0;
        for (int n = 5; n <= 50; n++) {
            double current = ReliabilityCalculator.calculateFailureRate(LAMBDA0, K, n);
            assertTrue(current >= prev, "λ should be non-decreasing at n=" + n);
            prev = current;
        }
    }

    @Test
    void failureRate_zeroK_alwaysReturnsLambdaZero() {
        // When k=0 the formula reduces to λ = λ₀ regardless of n
        for (int n = 5; n <= 20; n++) {
            assertEquals(LAMBDA0,
                    ReliabilityCalculator.calculateFailureRate(LAMBDA0, 0.0, n),
                    1e-12);
        }
    }

    // ------------------------------------------------------------------
    // calculateMtbf
    // ------------------------------------------------------------------

    @Test
    void mtbf_nominalLambda_returnsInverse() {
        assertEquals(1000.0, ReliabilityCalculator.calculateMtbf(0.001), 1e-9);
    }

    @Test
    void mtbf_zeroLambda_throwsArithmeticException() {
        assertThrows(ArithmeticException.class,
                () -> ReliabilityCalculator.calculateMtbf(0.0));
    }

    @Test
    void mtbf_negativeLambda_throwsArithmeticException() {
        assertThrows(ArithmeticException.class,
                () -> ReliabilityCalculator.calculateMtbf(-0.001));
    }

    // ------------------------------------------------------------------
    // isBelowCriticalMtbf
    // ------------------------------------------------------------------

    @Test
    void isBelowCritical_mtbfAbove500_returnsFalse() {
        assertFalse(ReliabilityCalculator.isBelowCriticalMtbf(500.0));
        assertFalse(ReliabilityCalculator.isBelowCriticalMtbf(1000.0));
    }

    @Test
    void isBelowCritical_mtbfBelow500_returnsTrue() {
        assertTrue(ReliabilityCalculator.isBelowCriticalMtbf(499.99));
        assertTrue(ReliabilityCalculator.isBelowCriticalMtbf(1.0));
    }

    @Test
    void isBelowCritical_mtbfExactly500_returnsFalse() {
        // Boundary: 500.0 is NOT below 500
        assertFalse(ReliabilityCalculator.isBelowCriticalMtbf(500.0));
    }
}
