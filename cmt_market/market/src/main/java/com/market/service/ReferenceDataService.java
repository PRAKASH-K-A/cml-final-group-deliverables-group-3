package com.market.service;

import com.market.metrics.MarketDataMetrics;
import com.market.model.Security;
import com.market.repository.SecurityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reference Data Service - loads and caches securities.
 * Provides fast O(1) lookups for validation.
 */
@Service
public class ReferenceDataService {
    
    private static final Logger logger = LoggerFactory.getLogger(ReferenceDataService.class);
    
    private final SecurityRepository securityRepository;
    private final DatabasePriceUpdateService databasePriceUpdateService;
    private final MarketDataMetrics metrics;
    
    // In-memory cache
    private final Map<String, Security> securityCache = new ConcurrentHashMap<>();
    
    public ReferenceDataService(SecurityRepository securityRepository,
                                DatabasePriceUpdateService databasePriceUpdateService,
                                MarketDataMetrics metrics) {
        this.securityRepository = securityRepository;
        this.databasePriceUpdateService = databasePriceUpdateService;
        this.metrics = metrics;
    }
    
    /**
     * Initialize reference data on application startup.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void initialize() {
        logger.info("=== Initializing Market Data Microservice ===");
        
        // Step 1: Load reference data into cache
        loadSecurities();
        
        // Step 2: Initialize market data from historical executions
        databasePriceUpdateService.initializeMarketDataFromExecutions();
        
        logger.info("=== Market Data Microservice Initialization Complete ===");
    }
    
    /**
     * Load all securities from database into cache.
     */
    private void loadSecurities() {
        try {
            logger.info("Loading securities into cache...");
            
            List<Security> securities = securityRepository.findAll();
            
            for (Security security : securities) {
                securityCache.put(security.getSymbol(), security);
            }
            
            logger.info("Loaded {} securities into cache", securities.size());
            metrics.setCachedSecurities(securities.size());
            
        } catch (Exception e) {
            logger.error("Error loading securities", e);
        }
    }
    
    /**
     * Get a security by symbol (O(1) lookup).
     */
    public Security getSecurity(String symbol) {
        return securityCache.get(symbol);
    }
    
    /**
     * Check if a symbol is a valid security.
     */
    public boolean isValidSymbol(String symbol) {
        return securityCache.containsKey(symbol);
    }
    
    /**
     * Check if a symbol is a stock.
     */
    public boolean isStock(String symbol) {
        Security security = securityCache.get(symbol);
        return security != null && "CS".equals(security.getSecurityType());
    }
    
    /**
     * Get all cached securities.
     */
    public List<Security> getAllSecurities() {
        return List.copyOf(securityCache.values());
    }
    
    /**
     * Get cache statistics.
     */
    public Map<String, Integer> getCacheStats() {
        return Map.of("securities", securityCache.size());
    }
    
    /**
     * Refresh caches (reload from database).
     */
    public void refreshCaches() {
        logger.info("Refreshing reference data caches...");
        securityCache.clear();
        loadSecurities();
        logger.info("Reference data caches refreshed");
    }
}
