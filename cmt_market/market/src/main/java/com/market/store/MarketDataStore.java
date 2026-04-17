package com.market.store;

import com.market.model.MarketData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory store for market data (stock prices).
 * Thread-safe using ConcurrentHashMap for high-performance reads/writes.
 */
@Component
public class MarketDataStore {
    
    private static final Logger logger = LoggerFactory.getLogger(MarketDataStore.class);
    
    // O(1) lookup by symbol
    private final ConcurrentHashMap<String, MarketData> priceStore = new ConcurrentHashMap<>();
    
    /**
     * Update market data for a symbol.
     * Creates new entry if symbol doesn't exist, updates existing entry otherwise.
     */
    public void update(String symbol, MarketData data) {
        if (symbol == null || data == null) {
            logger.warn("Attempted to update with null symbol or data");
            return;
        }
        
        data.setLastUpdate(Instant.now());
        priceStore.put(symbol, data);
        logger.debug("Updated market data for {}: last={}, volume={}", symbol, data.getLast(), data.getVolume());
    }
    
    /**
     * Update only the last price for a symbol (from trade executions).
     */
    public void updateLastPrice(String symbol, double lastPrice, long volume) {
        MarketData existing = priceStore.get(symbol);
        
        if (existing != null) {
            // Update existing record
            existing.setLast(lastPrice);
            existing.setVolume(existing.getVolume() + volume);
            existing.setLastUpdate(Instant.now());
        } else {
            // Create new record
            MarketData newData = new MarketData(symbol, lastPrice, volume);
            priceStore.put(symbol, newData);
        }
        
        logger.debug("Updated last price for {}: {}", symbol, lastPrice);
    }
    
    /**
     * Get market data for a specific symbol.
     */
    public MarketData get(String symbol) {
        return priceStore.get(symbol);
    }
    
    /**
     * Get last price for a symbol (returns null if not found).
     */
    public Double getLastPrice(String symbol) {
        MarketData data = priceStore.get(symbol);
        return data != null ? data.getLast() : null;
    }
    
    /**
     * Get all market data (snapshot).
     */
    public List<MarketData> getAll() {
        return List.copyOf(priceStore.values());
    }
    
    /**
     * Get all symbols currently in the store.
     */
    public List<String> getAllSymbols() {
        return List.copyOf(priceStore.keySet());
    }
    
    /**
     * Check if a symbol exists in the store.
     */
    public boolean contains(String symbol) {
        return priceStore.containsKey(symbol);
    }
    
    /**
     * Get the number of symbols in the store.
     */
    public int size() {
        return priceStore.size();
    }
    
    /**
     * Clear all data (mainly for testing).
     */
    public void clear() {
        priceStore.clear();
        logger.info("Market data store cleared");
    }
    
    /**
     * Get a map of symbol -> last price for bulk operations.
     */
    public Map<String, Double> getLastPrices() {
        return priceStore.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().getLast()
                ));
    }
}
