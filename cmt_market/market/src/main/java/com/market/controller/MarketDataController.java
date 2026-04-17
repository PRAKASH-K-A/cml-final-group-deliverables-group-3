package com.market.controller;

import com.market.pricing.BlackScholesEngine;
import com.market.model.Security;
import com.market.repository.ExecutionRepository;
import com.market.service.ReferenceDataService;
import com.market.store.MarketDataStore;
import com.market.websocket.MarketDataWebSocketHandler;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST API controller for stock search, LTP lookup, and option chain computation.
 */
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class MarketDataController {
    
    private final MarketDataStore marketDataStore;
    private final ReferenceDataService referenceDataService;
    private final MarketDataWebSocketHandler webSocketHandler;
    private final ExecutionRepository executionRepository;
    private final BlackScholesEngine blackScholesEngine;
    
    public MarketDataController(MarketDataStore marketDataStore,
                                ReferenceDataService referenceDataService,
                                MarketDataWebSocketHandler webSocketHandler,
                                ExecutionRepository executionRepository,
                                BlackScholesEngine blackScholesEngine) {
        this.marketDataStore = marketDataStore;
        this.referenceDataService = referenceDataService;
        this.webSocketHandler = webSocketHandler;
        this.executionRepository = executionRepository;
        this.blackScholesEngine = blackScholesEngine;
    }
    
    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "Market Data Microservice");
        health.put("timestamp", System.currentTimeMillis());
        
        Map<String, Object> components = new HashMap<>();
        components.put("marketDataStore", marketDataStore.size() + " symbols");
        components.put("webSocketConnections", webSocketHandler.getActiveConnectionCount());
        components.put("webSocketSubscriptions", webSocketHandler.getTotalSubscriptions());
        
        health.put("components", components);
        return health;
    }
    
    /**
     * Get system statistics.
     */
    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("marketDataSymbols", marketDataStore.size());
        stats.putAll(referenceDataService.getCacheStats());
        stats.put("activeConnections", webSocketHandler.getActiveConnectionCount());
        stats.put("totalSubscriptions", webSocketHandler.getTotalSubscriptions());
        return stats;
    }
    
    /**
     * GET /api/stocks — returns all common stocks (security_type = 'CS') from security_master.
     * Used by the frontend search bar to load available symbols.
     */
    @GetMapping("/stocks")
    public List<Map<String, String>> getStocks() {
        List<Security> allSecurities = referenceDataService.getAllSecurities();
        List<Map<String, String>> stocks = new ArrayList<>();
        
        for (Security s : allSecurities) {
            if ("CS".equals(s.getSecurityType())) {
                Map<String, String> stock = new HashMap<>();
                stock.put("symbol", s.getSymbol());
                stock.put("description", s.getDescription());
                stocks.add(stock);
            }
        }
        return stocks;
    }
    
    /**
     * GET /api/stocks/{symbol}/ltp — returns latest traded price.
     * 1. Check in-memory MarketDataStore first (O(1))
     * 2. Fall back to executions table (DB query) if not in memory
     */
    @GetMapping("/stocks/{symbol}/ltp")
    public Map<String, Object> getStockLtp(@PathVariable String symbol) {
        Map<String, Object> response = new HashMap<>();
        response.put("symbol", symbol);
        
        // Try in-memory store first
        Double inMemoryPrice = marketDataStore.getLastPrice(symbol);
        if (inMemoryPrice != null) {
            response.put("ltp", inMemoryPrice);
            response.put("source", "memory");
            return response;
        }
        
        // Fall back to database
        Double dbPrice = executionRepository.getLatestPriceForSymbol(symbol);
        if (dbPrice != null) {
            // Cache it in memory for future lookups
            marketDataStore.updateLastPrice(symbol, dbPrice, 0);
            response.put("ltp", dbPrice);
            response.put("source", "database");
            return response;
        }
        
        response.put("ltp", null);
        response.put("source", "none");
        response.put("message", "No price data available for " + symbol);
        return response;
    }
    
    /**
     * POST /api/options/calculate — server-side Black-Scholes option chain computation.
     * 
     * Request body:
     * {
     *   "spotPrice": 150.0,
     *   "timeToExpiryDays": 30,
     *   "volatility": 0.25,
     *   "riskFreeRate": 0.05,
     *   "strikeMin": 130.0,
     *   "strikeMax": 170.0,
     *   "strikeStep": 5.0
     * }
     * 
     * Returns array of option prices (both calls and puts) for each strike.
     */
    @PostMapping("/options/calculate")
    public Map<String, Object> calculateOptionChain(@RequestBody Map<String, Object> request) {
        double spotPrice = ((Number) request.get("spotPrice")).doubleValue();
        int timeToExpiryDays = ((Number) request.get("timeToExpiryDays")).intValue();
        double volatility = ((Number) request.get("volatility")).doubleValue();
        double riskFreeRate = ((Number) request.getOrDefault("riskFreeRate", 0.05)).doubleValue();
        double strikeMin = ((Number) request.get("strikeMin")).doubleValue();
        double strikeMax = ((Number) request.get("strikeMax")).doubleValue();
        double strikeStep = ((Number) request.get("strikeStep")).doubleValue();
        
        double timeToExpiry = timeToExpiryDays / 365.0;
        
        List<Map<String, Object>> chain = new ArrayList<>();
        
        for (double strike = strikeMin; strike <= strikeMax + 0.001; strike += strikeStep) {
            Map<String, Object> row = new HashMap<>();
            row.put("strike", Math.round(strike * 100.0) / 100.0);
            
            // Call
            double callPrice = blackScholesEngine.computePrice(spotPrice, strike, timeToExpiry, volatility, riskFreeRate, 'C');
            double callDelta = blackScholesEngine.computeDelta(spotPrice, strike, timeToExpiry, volatility, riskFreeRate, 'C');
            double callGamma = blackScholesEngine.computeGamma(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
            double callVega = blackScholesEngine.computeVega(spotPrice, strike, timeToExpiry, volatility, riskFreeRate);
            
            row.put("callPrice", Math.round(callPrice * 10000.0) / 10000.0);
            row.put("callDelta", Math.round(callDelta * 10000.0) / 10000.0);
            row.put("callGamma", Math.round(callGamma * 10000.0) / 10000.0);
            row.put("callVega", Math.round(callVega * 10000.0) / 10000.0);
            
            // Put
            double putPrice = blackScholesEngine.computePrice(spotPrice, strike, timeToExpiry, volatility, riskFreeRate, 'P');
            double putDelta = blackScholesEngine.computeDelta(spotPrice, strike, timeToExpiry, volatility, riskFreeRate, 'P');
            
            row.put("putPrice", Math.round(putPrice * 10000.0) / 10000.0);
            row.put("putDelta", Math.round(putDelta * 10000.0) / 10000.0);
            row.put("putGamma", Math.round(callGamma * 10000.0) / 10000.0); // Gamma same for call/put
            row.put("putVega", Math.round(callVega * 10000.0) / 10000.0);   // Vega same for call/put
            
            // ATM indicator
            row.put("isATM", Math.abs(strike - spotPrice) < strikeStep / 2.0);
            
            chain.add(row);
        }
        
        Map<String, Object> response = new HashMap<>();
        response.put("spotPrice", spotPrice);
        response.put("timeToExpiryDays", timeToExpiryDays);
        response.put("volatility", volatility);
        response.put("riskFreeRate", riskFreeRate);
        response.put("chain", chain);
        
        return response;
    }
    
    /**
     * Get all market data (snapshot).
     */
    @GetMapping("/market-data")
    public Map<String, Object> getMarketData() {
        Map<String, Object> response = new HashMap<>();
        response.put("count", marketDataStore.size());
        response.put("data", marketDataStore.getAll());
        return response;
    }
}
