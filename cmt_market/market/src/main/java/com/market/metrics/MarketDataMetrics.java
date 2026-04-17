package com.market.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Metrics and telemetry for market data microservice.
 */
@Component
public class MarketDataMetrics {
    
    private final MeterRegistry meterRegistry;
    
    // Counters
    private final Counter marketDataUpdates;
    private final Counter databaseErrors;
    private final Counter websocketBroadcasts;
    
    // Timers
    private final Timer blackScholesComputeTime;
    private final Timer databaseQueryTime;
    
    // Gauges
    private final AtomicLong activeWebSocketConnections = new AtomicLong(0);
    private final AtomicLong totalSubscriptions = new AtomicLong(0);
    private final AtomicLong cachedSecurities = new AtomicLong(0);
    
    public MarketDataMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        
        this.marketDataUpdates = Counter.builder("market.data.updates")
                .description("Total number of market data updates")
                .register(meterRegistry);
        
        this.databaseErrors = Counter.builder("market.database.errors")
                .description("Total number of database errors")
                .register(meterRegistry);
        
        this.websocketBroadcasts = Counter.builder("market.websocket.broadcasts")
                .description("Total number of WebSocket broadcasts")
                .register(meterRegistry);
        
        this.blackScholesComputeTime = Timer.builder("market.blackscholes.time")
                .description("Time taken for Black-Scholes computation")
                .register(meterRegistry);
        
        this.databaseQueryTime = Timer.builder("market.database.query.time")
                .description("Time taken for database queries")
                .register(meterRegistry);
        
        meterRegistry.gauge("market.websocket.connections", activeWebSocketConnections);
        meterRegistry.gauge("market.websocket.subscriptions", totalSubscriptions);
        meterRegistry.gauge("market.cache.securities", cachedSecurities);
    }
    
    public void incrementMarketDataUpdates() { marketDataUpdates.increment(); }
    public void incrementDatabaseErrors() { databaseErrors.increment(); }
    public void incrementWebSocketBroadcasts() { websocketBroadcasts.increment(); }
    
    public Timer.Sample startBlackScholesTimer() { return Timer.start(meterRegistry); }
    public void recordBlackScholesTime(Timer.Sample sample) { sample.stop(blackScholesComputeTime); }
    
    public Timer.Sample startDatabaseQueryTimer() { return Timer.start(meterRegistry); }
    public void recordDatabaseQueryTime(Timer.Sample sample) { sample.stop(databaseQueryTime); }
    
    public void setActiveWebSocketConnections(long count) { activeWebSocketConnections.set(count); }
    public void setTotalSubscriptions(long count) { totalSubscriptions.set(count); }
    public void setCachedSecurities(long count) { cachedSecurities.set(count); }
}
