package com.market.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MarketData {
    private String symbol;
    private double bid;
    private double offer;
    private double last;
    private double close;
    private long volume;
    private Instant lastUpdate;
    
    // Constructor for database-driven updates (only last price and volume)
    public MarketData(String symbol, double last, long volume) {
        this.symbol = symbol;
        this.last = last;
        this.volume = volume;
        this.lastUpdate = Instant.now();
        // bid/offer will be set separately or remain 0
    }
}
