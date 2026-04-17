package com.market.service;

import com.market.metrics.MarketDataMetrics;
import com.market.model.Execution;
import com.market.model.MarketData;
import com.market.repository.ExecutionRepository;
import com.market.store.MarketDataStore;
import com.market.websocket.MarketDataWebSocketHandler;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Service that polls the database for new trade executions and updates market prices.
 * Runs on a scheduled interval to consume executions from the trading system.
 */
@Service
public class DatabasePriceUpdateService {
    
    private static final Logger logger = LoggerFactory.getLogger(DatabasePriceUpdateService.class);
    
    private final ExecutionRepository executionRepository;
    private final MarketDataStore marketDataStore;
    private final MarketDataWebSocketHandler webSocketHandler;
    private final MarketDataMetrics metrics;
    
    @Value("${market.database.poll-interval-ms:1000}")
    private long pollIntervalMs;
    
    // Track last processed match_time_micros (epoch microseconds)
    private long lastProcessedMicros;
    
    public DatabasePriceUpdateService(ExecutionRepository executionRepository,
                                      MarketDataStore marketDataStore,
                                      MarketDataWebSocketHandler webSocketHandler,
                                      MarketDataMetrics metrics) {
        this.executionRepository = executionRepository;
        this.marketDataStore = marketDataStore;
        this.webSocketHandler = webSocketHandler;
        this.metrics = metrics;
        
        // Initialize to 1 hour ago in microseconds
        this.lastProcessedMicros = (System.currentTimeMillis() - 3600000L) * 1000L;
    }
    
    /**
     * Poll database for new executions and update market prices.
     * Scheduled to run at fixed interval (default: every 1 second).
     */
    @Scheduled(fixedDelayString = "${market.database.poll-interval-ms:1000}")
    public void pollExecutionsAndUpdatePrices() {
        Timer.Sample dbTimer = metrics.startDatabaseQueryTimer();
        try {
            // Get new executions since last poll
            List<Execution> newExecutions = executionRepository.findExecutionsAfter(lastProcessedMicros);
            metrics.recordDatabaseQueryTime(dbTimer);
            
            if (newExecutions.isEmpty()) {
                return; // No new executions
            }
            
            logger.info("Processing {} new executions", newExecutions.size());
            
            // Process each execution
            for (Execution execution : newExecutions) {
                processExecution(execution);
                
                // Update last processed time
                if (execution.getMatchTimeMicros() > lastProcessedMicros) {
                    lastProcessedMicros = execution.getMatchTimeMicros();
                }
            }
            
            logger.debug("Updated lastProcessedMicros to {}", lastProcessedMicros);
            
        } catch (Exception e) {
            metrics.incrementDatabaseErrors();
            logger.error("Error polling executions from database", e);
        }
    }
    
    /**
     * Process a single execution and update market data.
     */
    private void processExecution(Execution execution) {
        String symbol = execution.getSymbol();
        double execPrice = execution.getExecPrice();
        long execQty = execution.getExecQty();
        
        // Update market data store
        marketDataStore.updateLastPrice(symbol, execPrice, execQty);
        metrics.incrementMarketDataUpdates();
        
        // Get updated market data
        MarketData marketData = marketDataStore.get(symbol);
        
        // Broadcast to WebSocket clients
        if (marketData != null) {
            webSocketHandler.broadcastMarketDataUpdate(symbol, marketData);
        }
        
        logger.debug("Processed execution: symbol={}, price={}, qty={}", symbol, execPrice, execQty);
    }
    
    /**
     * Initialize market data from historical executions (on startup).
     */
    public void initializeMarketDataFromExecutions() {
        logger.info("Initializing market data from recent executions...");
        
        try {
            List<Map<String, Object>> priceData = executionRepository.getLatestPricesBySymbol();
            
            for (Map<String, Object> row : priceData) {
                String symbol = (String) row.get("symbol");
                Double avgPrice = (Double) row.get("avg_price");
                Long volume = row.get("volume") != null ? ((Number) row.get("volume")).longValue() : 0L;
                
                if (avgPrice != null) {
                    MarketData marketData = new MarketData(symbol, avgPrice, volume);
                    marketDataStore.update(symbol, marketData);
                    logger.debug("Initialized market data for {}: price={}, volume={}", symbol, avgPrice, volume);
                }
            }
            
            logger.info("Market data initialized for {} symbols", priceData.size());
            
        } catch (Exception e) {
            logger.error("Error initializing market data from executions", e);
        }
    }
    
    /**
     * Get the last processed timestamp in microseconds.
     */
    public long getLastProcessedMicros() {
        return lastProcessedMicros;
    }
}
