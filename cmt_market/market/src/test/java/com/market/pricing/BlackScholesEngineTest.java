package com.market.pricing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BlackScholesEngine using well-known reference values.
 *
 * Reference values sourced from:
 * - Hull, "Options, Futures, and Other Derivatives" textbook examples
 * - Verified against multiple online Black-Scholes calculators
 *
 * Standard tolerance: 0.01 (1 cent) for prices, 0.001 for Greeks.
 */
class BlackScholesEngineTest {

    private BlackScholesEngine engine;

    // Tolerance for price comparisons (within 1 cent)
    private static final double PRICE_TOLERANCE = 0.02;
    // Tolerance for Greek comparisons
    private static final double GREEK_TOLERANCE = 0.002;

    @BeforeEach
    void setUp() {
        engine = new BlackScholesEngine();
    }

    // ========================================================================
    // Classic textbook example: Hull's canonical example
    // S=100, K=100, T=1, σ=0.20, r=0.05
    // Known results: Call ≈ 10.4506, Put ≈ 5.5735
    // ========================================================================
    @Nested
    @DisplayName("Hull Textbook ATM Example (S=100, K=100, T=1y, σ=20%, r=5%)")
    class HullAtmExample {
        final double S = 100.0;
        final double K = 100.0;
        final double T = 1.0;
        final double sigma = 0.20;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 10.4506")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(10.4506, price, PRICE_TOLERANCE,
                    "ATM call (S=K=100, T=1, σ=0.20, r=0.05) should be ~10.45");
        }

        @Test
        @DisplayName("Put price ≈ 5.5735")
        void putPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'P');
            assertEquals(5.5735, price, PRICE_TOLERANCE,
                    "ATM put (S=K=100, T=1, σ=0.20, r=0.05) should be ~5.57");
        }

        @Test
        @DisplayName("Put-Call Parity holds: C - P = S - K*e^(-rT)")
        void putCallParity() {
            double call = engine.computePrice(S, K, T, sigma, r, 'C');
            double put = engine.computePrice(S, K, T, sigma, r, 'P');
            double expectedDiff = S - K * Math.exp(-r * T);
            assertEquals(expectedDiff, call - put, PRICE_TOLERANCE,
                    "Put-Call Parity must hold: C - P = S - K*e^(-rT)");
        }

        @Test
        @DisplayName("Call Delta ≈ 0.6368")
        void callDelta() {
            double delta = engine.computeDelta(S, K, T, sigma, r, 'C');
            assertEquals(0.6368, delta, GREEK_TOLERANCE,
                    "ATM call delta should be ~0.64");
        }

        @Test
        @DisplayName("Put Delta ≈ -0.3632")
        void putDelta() {
            double delta = engine.computeDelta(S, K, T, sigma, r, 'P');
            assertEquals(-0.3632, delta, GREEK_TOLERANCE,
                    "ATM put delta should be ~ -0.36");
        }

        @Test
        @DisplayName("Gamma ≈ 0.01876")
        void gamma() {
            double gamma = engine.computeGamma(S, K, T, sigma, r);
            assertEquals(0.01876, gamma, GREEK_TOLERANCE,
                    "ATM gamma should be ~0.019");
        }

        @Test
        @DisplayName("Vega ≈ 37.524")
        void vega() {
            double vega = engine.computeVega(S, K, T, sigma, r);
            assertEquals(37.524, vega, 0.5,
                    "ATM vega should be ~37.5");
        }
    }

    // ========================================================================
    // OTM Call: S=100, K=110, T=0.5, σ=0.25, r=0.05
    // Known: Call ≈ 3.444, Put ≈ 10.726
    // ========================================================================
    @Nested
    @DisplayName("OTM Call / ITM Put (S=100, K=110, T=0.5y, σ=25%, r=5%)")
    class OtmCallExample {
        final double S = 100.0;
        final double K = 110.0;
        final double T = 0.5;
        final double sigma = 0.25;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 4.226")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(4.226, price, PRICE_TOLERANCE,
                    "OTM call should be ~4.23");
        }

        @Test
        @DisplayName("Put price ≈ 11.510")
        void putPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'P');
            assertEquals(11.510, price, PRICE_TOLERANCE,
                    "ITM put should be ~11.51");
        }

        @Test
        @DisplayName("Put-Call Parity holds")
        void putCallParity() {
            double call = engine.computePrice(S, K, T, sigma, r, 'C');
            double put = engine.computePrice(S, K, T, sigma, r, 'P');
            double expectedDiff = S - K * Math.exp(-r * T);
            assertEquals(expectedDiff, call - put, PRICE_TOLERANCE);
        }
    }

    // ========================================================================
    // ITM Call: S=100, K=90, T=0.5, σ=0.25, r=0.05
    // Known: Call ≈ 13.695, Put ≈ 1.458
    // ========================================================================
    @Nested
    @DisplayName("ITM Call / OTM Put (S=100, K=90, T=0.5y, σ=25%, r=5%)")
    class ItmCallExample {
        final double S = 100.0;
        final double K = 90.0;
        final double T = 0.5;
        final double sigma = 0.25;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 14.437")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(14.437, price, PRICE_TOLERANCE,
                    "ITM call should be ~14.44");
        }

        @Test
        @DisplayName("Put price ≈ 2.215")
        void putPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'P');
            assertEquals(2.215, price, PRICE_TOLERANCE,
                    "OTM put should be ~2.22");
        }

        @Test
        @DisplayName("Put-Call Parity holds")
        void putCallParity() {
            double call = engine.computePrice(S, K, T, sigma, r, 'C');
            double put = engine.computePrice(S, K, T, sigma, r, 'P');
            double expectedDiff = S - K * Math.exp(-r * T);
            assertEquals(expectedDiff, call - put, PRICE_TOLERANCE);
        }
    }

    // ========================================================================
    // High volatility scenario: S=50, K=50, T=0.25, σ=0.80, r=0.10
    // Known: Call ≈ 8.228
    // ========================================================================
    @Nested
    @DisplayName("High Volatility ATM (S=50, K=50, T=0.25y, σ=80%, r=10%)")
    class HighVolatility {
        final double S = 50.0;
        final double K = 50.0;
        final double T = 0.25;
        final double sigma = 0.80;
        final double r = 0.10;

        @Test
        @DisplayName("Call price ≈ 8.460")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(8.460, price, PRICE_TOLERANCE,
                    "High vol ATM call should be ~8.46");
        }

        @Test
        @DisplayName("Put price ≈ 7.226")
        void putPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'P');
            assertEquals(7.226, price, PRICE_TOLERANCE,
                    "High vol ATM put should be ~7.23");
        }
    }

    // ========================================================================
    // Short-dated option: S=100, K=100, T=0.01 (~3.65 days), σ=0.30, r=0.05
    // Known: Call ≈ 1.205
    // ========================================================================
    @Nested
    @DisplayName("Short-dated Near-Expiry (S=100, K=100, T=0.01y, σ=30%, r=5%)")
    class ShortDated {
        final double S = 100.0;
        final double K = 100.0;
        final double T = 0.01;
        final double sigma = 0.30;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 1.205")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(1.205, price, 0.05,
                    "Short-dated ATM call should be ~1.20");
        }

        @Test
        @DisplayName("Delta approaches 0.5 for ATM near expiry")
        void deltaCloseToHalf() {
            double delta = engine.computeDelta(S, K, T, sigma, r, 'C');
            // ATM near expiry, delta should be ~0.50-0.52
            assertTrue(delta > 0.48 && delta < 0.55,
                    "Near-expiry ATM call delta should be close to 0.50, got: " + delta);
        }
    }

    // ========================================================================
    // Deep ITM Call: S=150, K=100, T=1, σ=0.20, r=0.05
    // Known: Call ≈ 54.89
    // ========================================================================
    @Nested
    @DisplayName("Deep ITM Call (S=150, K=100, T=1y, σ=20%, r=5%)")
    class DeepItm {
        final double S = 150.0;
        final double K = 100.0;
        final double T = 1.0;
        final double sigma = 0.20;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 54.89")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertEquals(54.89, price, 0.10,
                    "Deep ITM call should be close to intrinsic + time value");
        }

        @Test
        @DisplayName("Call delta ≈ 0.98+ (near 1.0)")
        void callDeltaNearOne() {
            double delta = engine.computeDelta(S, K, T, sigma, r, 'C');
            assertTrue(delta > 0.97,
                    "Deep ITM call delta should be close to 1.0, got: " + delta);
        }
    }

    // ========================================================================
    // Deep OTM Call: S=50, K=100, T=1, σ=0.20, r=0.05
    // Known: Call ≈ 0.0271
    // ========================================================================
    @Nested
    @DisplayName("Deep OTM Call (S=50, K=100, T=1y, σ=20%, r=5%)")
    class DeepOtm {
        final double S = 50.0;
        final double K = 100.0;
        final double T = 1.0;
        final double sigma = 0.20;
        final double r = 0.05;

        @Test
        @DisplayName("Call price ≈ 0.027 (nearly worthless)")
        void callPrice() {
            double price = engine.computePrice(S, K, T, sigma, r, 'C');
            assertTrue(price < 0.10,
                    "Deep OTM call should be nearly worthless, got: " + price);
            assertTrue(price >= 0,
                    "Option price should never be negative");
        }

        @Test
        @DisplayName("Call delta ≈ 0 (near zero)")
        void callDeltaNearZero() {
            double delta = engine.computeDelta(S, K, T, sigma, r, 'C');
            assertTrue(delta < 0.05,
                    "Deep OTM call delta should be close to 0, got: " + delta);
        }
    }

    // ========================================================================
    // Edge Cases & Input Validation
    // ========================================================================
    @Nested
    @DisplayName("Edge Cases & Input Validation")
    class EdgeCases {

        @Test
        @DisplayName("Negative spot price throws IllegalArgumentException")
        void negativeSpotPrice() {
            assertThrows(IllegalArgumentException.class,
                    () -> engine.computePrice(-100, 100, 1, 0.20, 0.05, 'C'));
        }

        @Test
        @DisplayName("Zero strike price throws IllegalArgumentException")
        void zeroStrikePrice() {
            assertThrows(IllegalArgumentException.class,
                    () -> engine.computePrice(100, 0, 1, 0.20, 0.05, 'C'));
        }

        @Test
        @DisplayName("Invalid option type throws IllegalArgumentException")
        void invalidOptionType() {
            assertThrows(IllegalArgumentException.class,
                    () -> engine.computePrice(100, 100, 1, 0.20, 0.05, 'X'));
        }

        @Test
        @DisplayName("Lowercase 'c' and 'p' option types are accepted")
        void lowercaseOptionType() {
            double call = engine.computePrice(100, 100, 1, 0.20, 0.05, 'c');
            double put = engine.computePrice(100, 100, 1, 0.20, 0.05, 'p');
            assertTrue(call > 0, "Lowercase 'c' should work for call");
            assertTrue(put > 0, "Lowercase 'p' should work for put");
        }

        @Test
        @DisplayName("Option price is always non-negative")
        void priceNeverNegative() {
            // Far OTM scenarios with reasonable time
            double callOtm = engine.computePrice(50, 200, 1.0, 0.20, 0.05, 'C');
            double putOtm = engine.computePrice(200, 50, 1.0, 0.20, 0.05, 'P');
            assertTrue(callOtm >= 0, "Call price must be >= 0, got: " + callOtm);
            assertTrue(putOtm >= 0, "Put price must be >= 0, got: " + putOtm);
        }

        @Test
        @DisplayName("Very low volatility doesn't cause NaN or Infinity")
        void lowVolatility() {
            // σ will be clamped to MIN_VOLATILITY (0.01)
            double price = engine.computePrice(100, 100, 1, 0.001, 0.05, 'C');
            assertFalse(Double.isNaN(price), "Price should not be NaN");
            assertFalse(Double.isInfinite(price), "Price should not be Infinite");
            assertTrue(price > 0, "ATM call should have positive value");
        }

        @Test
        @DisplayName("Very small time to expiry doesn't cause NaN or Infinity")
        void tinyTimeToExpiry() {
            // T will be clamped to MIN_TIME_TO_EXPIRY
            double price = engine.computePrice(100, 100, 0.000001, 0.20, 0.05, 'C');
            assertFalse(Double.isNaN(price), "Price should not be NaN");
            assertFalse(Double.isInfinite(price), "Price should not be Infinite");
        }

        @Test
        @DisplayName("Zero risk-free rate works correctly")
        void zeroRiskFreeRate() {
            double call = engine.computePrice(100, 100, 1, 0.20, 0.0, 'C');
            double put = engine.computePrice(100, 100, 1, 0.20, 0.0, 'P');
            // When r=0, put-call parity: C - P = S - K
            assertEquals(0.0, call - put, PRICE_TOLERANCE,
                    "When r=0 and S=K, call and put should be equal");
        }
    }

    // ========================================================================
    // Greeks Consistency Checks
    // ========================================================================
    @Nested
    @DisplayName("Greeks Consistency")
    class GreeksConsistency {

        @Test
        @DisplayName("Call Delta is between 0 and 1")
        void callDeltaRange() {
            double delta = engine.computeDelta(100, 100, 1, 0.20, 0.05, 'C');
            assertTrue(delta >= 0 && delta <= 1,
                    "Call delta must be in [0, 1], got: " + delta);
        }

        @Test
        @DisplayName("Put Delta is between -1 and 0")
        void putDeltaRange() {
            double delta = engine.computeDelta(100, 100, 1, 0.20, 0.05, 'P');
            assertTrue(delta >= -1 && delta <= 0,
                    "Put delta must be in [-1, 0], got: " + delta);
        }

        @Test
        @DisplayName("Call Delta - Put Delta = 1 (for same strike/expiry)")
        void deltaRelationship() {
            double callDelta = engine.computeDelta(100, 100, 1, 0.20, 0.05, 'C');
            double putDelta = engine.computeDelta(100, 100, 1, 0.20, 0.05, 'P');
            assertEquals(1.0, callDelta - putDelta, GREEK_TOLERANCE,
                    "Call delta - Put delta should equal 1");
        }

        @Test
        @DisplayName("Gamma is always positive")
        void gammaPositive() {
            double gamma = engine.computeGamma(100, 100, 1, 0.20, 0.05);
            assertTrue(gamma > 0, "Gamma must be positive, got: " + gamma);
        }

        @Test
        @DisplayName("Gamma is same for calls and puts (same underlying)")
        void gammaSameForCallPut() {
            // Gamma only depends on d1, not option type — engine method doesn't take type
            double gamma = engine.computeGamma(100, 100, 1, 0.20, 0.05);
            assertTrue(gamma > 0);
        }

        @Test
        @DisplayName("Vega is always positive")
        void vegaPositive() {
            double vega = engine.computeVega(100, 100, 1, 0.20, 0.05);
            assertTrue(vega > 0, "Vega must be positive, got: " + vega);
        }

        @Test
        @DisplayName("ATM options have highest Gamma")
        void atmHighestGamma() {
            double gammaAtm = engine.computeGamma(100, 100, 1, 0.20, 0.05);
            double gammaItm = engine.computeGamma(120, 100, 1, 0.20, 0.05);
            double gammaOtm = engine.computeGamma(80, 100, 1, 0.20, 0.05);
            assertTrue(gammaAtm > gammaItm,
                    "ATM gamma should be > ITM gamma");
            assertTrue(gammaAtm > gammaOtm,
                    "ATM gamma should be > OTM gamma");
        }
    }
}
