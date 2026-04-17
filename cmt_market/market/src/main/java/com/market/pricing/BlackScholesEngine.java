package com.market.pricing;

import org.apache.commons.math3.distribution.NormalDistribution;
import org.springframework.stereotype.Component;

/**
 * Black-Scholes Options Pricing Engine
 * 
 * Computes fair value of European call and put options using the Black-Scholes model.
 * 
 * Formula:
 * Call Price = S * N(d1) - K * e^(-r*T) * N(d2)
 * Put Price  = K * e^(-r*T) * N(-d2) - S * N(-d1)
 * 
 * Where:
 * d1 = [ln(S/K) + (r + σ²/2)*T] / (σ * √T)
 * d2 = d1 - σ * √T
 * 
 * S = Current stock price
 * K = Strike price
 * T = Time to expiration (years)
 * r = Risk-free rate
 * σ = Volatility
 * N(x) = Cumulative normal distribution
 */
@Component
public class BlackScholesEngine {
    
    private static final NormalDistribution normalDist = new NormalDistribution(0, 1);
    private static final double MIN_TIME_TO_EXPIRY = 0.0001; // ~1 hour minimum
    private static final double MIN_VOLATILITY = 0.01; // 1% minimum
    private static final double MAX_D_VALUE = 10.0; // Clamp extreme values
    
    /**
     * Compute option price using Black-Scholes formula.
     * 
     * @param spotPrice Current underlying stock price (S)
     * @param strike Strike price (K)
     * @param timeToExpiry Time to expiration in years (T)
     * @param volatility Annualized volatility (σ)
     * @param riskFreeRate Risk-free interest rate (r)
     * @param optionType 'C' for Call, 'P' for Put
     * @return Fair value of the option
     */
    public double computePrice(double spotPrice, double strike, double timeToExpiry,
                                double volatility, double riskFreeRate, char optionType) {
        
        // Input validation
        if (spotPrice <= 0 || strike <= 0) {
            throw new IllegalArgumentException("Spot price and strike must be positive");
        }
        
        // Handle edge cases
        timeToExpiry = Math.max(timeToExpiry, MIN_TIME_TO_EXPIRY);
        volatility = Math.max(volatility, MIN_VOLATILITY);
        
        // If time to expiry is effectively zero, return intrinsic value
        if (timeToExpiry < 0.0001) {
            return intrinsicValue(spotPrice, strike, optionType);
        }
        
        // Compute d1 and d2
        double d1 = computeD1(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
        double d2 = d1 - volatility * Math.sqrt(timeToExpiry);
        
        // Clamp extreme values for numerical stability
        d1 = clamp(d1, -MAX_D_VALUE, MAX_D_VALUE);
        d2 = clamp(d2, -MAX_D_VALUE, MAX_D_VALUE);
        
        // Compute cumulative normal distribution values
        double nd1 = normalDist.cumulativeProbability(d1);
        double nd2 = normalDist.cumulativeProbability(d2);
        
        // Compute discount factor
        double discountFactor = Math.exp(-riskFreeRate * timeToExpiry);
        
        // Calculate option price based on type
        if (optionType == 'C' || optionType == 'c') {
            // Call option: S * N(d1) - K * e^(-r*T) * N(d2)
            return spotPrice * nd1 - strike * discountFactor * nd2;
        } else if (optionType == 'P' || optionType == 'p') {
            // Put option: K * e^(-r*T) * N(-d2) - S * N(-d1)
            double nMinusD1 = normalDist.cumulativeProbability(-d1);
            double nMinusD2 = normalDist.cumulativeProbability(-d2);
            return strike * discountFactor * nMinusD2 - spotPrice * nMinusD1;
        } else {
            throw new IllegalArgumentException("Invalid option type: " + optionType + ". Use 'C' or 'P'");
        }
    }
    
    /**
     * Compute d1 parameter for Black-Scholes.
     */
    private double computeD1(double spotPrice, double strike, double timeToExpiry,
                             double volatility, double riskFreeRate) {
        double numerator = Math.log(spotPrice / strike) + 
                          (riskFreeRate + 0.5 * volatility * volatility) * timeToExpiry;
        double denominator = volatility * Math.sqrt(timeToExpiry);
        return numerator / denominator;
    }
    
    /**
     * Compute intrinsic value (for options at or near expiry).
     */
    private double intrinsicValue(double spotPrice, double strike, char optionType) {
        if (optionType == 'C' || optionType == 'c') {
            return Math.max(0, spotPrice - strike);
        } else {
            return Math.max(0, strike - spotPrice);
        }
    }
    
    /**
     * Clamp a value between min and max.
     */
    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
    
    /**
     * Compute Delta (rate of change of option price with respect to underlying price).
     * 
     * Call Delta = N(d1)
     * Put Delta = N(d1) - 1
     */
    public double computeDelta(double spotPrice, double strike, double timeToExpiry,
                               double volatility, double riskFreeRate, char optionType) {
        timeToExpiry = Math.max(timeToExpiry, MIN_TIME_TO_EXPIRY);
        volatility = Math.max(volatility, MIN_VOLATILITY);
        
        double d1 = computeD1(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
        d1 = clamp(d1, -MAX_D_VALUE, MAX_D_VALUE);
        
        double nd1 = normalDist.cumulativeProbability(d1);
        
        if (optionType == 'C' || optionType == 'c') {
            return nd1;
        } else {
            return nd1 - 1;
        }
    }
    
    /**
     * Compute Gamma (rate of change of delta with respect to underlying price).
     * 
     * Gamma = N'(d1) / (S * σ * √T)
     */
    public double computeGamma(double spotPrice, double strike, double timeToExpiry,
                               double volatility, double riskFreeRate) {
        timeToExpiry = Math.max(timeToExpiry, MIN_TIME_TO_EXPIRY);
        volatility = Math.max(volatility, MIN_VOLATILITY);
        
        double d1 = computeD1(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
        d1 = clamp(d1, -MAX_D_VALUE, MAX_D_VALUE);
        
        double nPrimeD1 = normalDist.density(d1);
        return nPrimeD1 / (spotPrice * volatility * Math.sqrt(timeToExpiry));
    }
    
    /**
     * Compute Vega (sensitivity to volatility changes).
     * 
     * Vega = S * N'(d1) * √T
     */
    public double computeVega(double spotPrice, double strike, double timeToExpiry,
                              double volatility, double riskFreeRate) {
        timeToExpiry = Math.max(timeToExpiry, MIN_TIME_TO_EXPIRY);
        volatility = Math.max(volatility, MIN_VOLATILITY);
        
        double d1 = computeD1(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
        d1 = clamp(d1, -MAX_D_VALUE, MAX_D_VALUE);
        
        double nPrimeD1 = normalDist.density(d1);
        return spotPrice * nPrimeD1 * Math.sqrt(timeToExpiry);
    }
}
