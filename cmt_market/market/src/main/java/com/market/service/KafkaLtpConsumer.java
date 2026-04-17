package com.market.service;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.market.metrics.MarketDataMetrics;
import com.market.model.MarketData;
import com.market.store.MarketDataStore;
import com.market.websocket.MarketDataWebSocketHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Kafka consumer for LTP (Last Traded Price) updates.
 * 
 * Consumes from the 'ltp-updates' topic in batch mode.
 * Messages arrive at high rate keyed by symbol.
 * Strategy: poll all available messages, keep only the latest per symbol,
 * discard the rest, then broadcast the latest prices.
 * 
 * Message format:
 * {
 *   "symbol": "GOOG",
 *   "ltp": 50.000000,
 *   "timestampMicros": 1776055925281345
 * }
 */
@Service
public class KafkaLtpConsumer {
    
    private static final Logger logger = LoggerFactory.getLogger(KafkaLtpConsumer.class);
    
    private final MarketDataStore marketDataStore;
    private final MarketDataWebSocketHandler webSocketHandler;
    private final MarketDataMetrics metrics;
    private final ConsumerFactory<String, String> consumerFactory;
    private final Gson gson = new Gson();
    
    @Value("${market.kafka.topic:ltp-updates}")
    private String topic;
    
    private KafkaConsumer<String, String> consumer;
    private volatile boolean running = true;
    
    public KafkaLtpConsumer(MarketDataStore marketDataStore,
                            MarketDataWebSocketHandler webSocketHandler,
                            MarketDataMetrics metrics,
                            ConsumerFactory<String, String> consumerFactory) {
        this.marketDataStore = marketDataStore;
        this.webSocketHandler = webSocketHandler;
        this.metrics = metrics;
        this.consumerFactory = consumerFactory;
    }
    
    @PostConstruct
    public void initialize() {
        try {
            consumer = (KafkaConsumer<String, String>) consumerFactory.createConsumer();
            consumer.subscribe(Collections.singletonList(topic));
            logger.info("Kafka LTP consumer initialized, subscribed to topic: {}", topic);
        } catch (Exception e) {
            logger.error("Failed to initialize Kafka consumer. LTP updates via Kafka will be unavailable.", e);
        }
    }
    
    /**
     * Scheduled poll: consume all available messages, keep only latest per symbol.
     * Runs every 200ms by default.
     */
    @Scheduled(fixedDelayString = "${market.kafka.consume-interval-ms:200}")
    public void consumeLatestPrices() {
        if (consumer == null || !running) {
            return;
        }
        
        try {
            // Poll all available messages (short timeout = grab what's there)
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(50));
            
            if (records.isEmpty()) {
                return;
            }
            
            // Keep only the latest message per symbol (key)
            Map<String, LtpMessage> latestBySymbol = new HashMap<>();
            
            for (ConsumerRecord<String, String> record : records) {
                try {
                    LtpMessage msg = parseLtpMessage(record.value());
                    if (msg != null) {
                        // Keep only the one with the highest timestampMicros per symbol
                        LtpMessage existing = latestBySymbol.get(msg.symbol);
                        if (existing == null || msg.timestampMicros > existing.timestampMicros) {
                            latestBySymbol.put(msg.symbol, msg);
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Failed to parse Kafka LTP message: {}", record.value(), e);
                }
            }
            
            // Commit offsets — effectively discards all consumed (older) messages
            consumer.commitSync();
            
            // Process latest price per symbol
            for (Map.Entry<String, LtpMessage> entry : latestBySymbol.entrySet()) {
                String symbol = entry.getKey();
                LtpMessage msg = entry.getValue();
                
                // Update in-memory store
                marketDataStore.updateLastPrice(symbol, msg.ltp, 0);
                metrics.incrementMarketDataUpdates();
                
                // Get updated market data and broadcast to WebSocket subscribers
                MarketData marketData = marketDataStore.get(symbol);
                if (marketData != null) {
                    webSocketHandler.broadcastMarketDataUpdate(symbol, marketData);
                }
                
                logger.debug("Kafka LTP update: symbol={}, ltp={}, ts={}", symbol, msg.ltp, msg.timestampMicros);
            }
            
            if (!latestBySymbol.isEmpty()) {
                logger.info("Processed Kafka LTP batch: {} messages consumed, {} symbols updated",
                           records.count(), latestBySymbol.size());
            }
            
        } catch (Exception e) {
            logger.error("Error consuming from Kafka LTP topic", e);
        }
    }
    
    private LtpMessage parseLtpMessage(String json) {
        try {
            JsonObject obj = gson.fromJson(json, JsonObject.class);
            LtpMessage msg = new LtpMessage();
            msg.symbol = obj.get("symbol").getAsString();
            msg.ltp = obj.get("ltp").getAsDouble();
            msg.timestampMicros = obj.get("timestampMicros").getAsLong();
            return msg;
        } catch (Exception e) {
            logger.warn("Malformed LTP message: {}", json);
            return null;
        }
    }
    
    @PreDestroy
    public void shutdown() {
        running = false;
        if (consumer != null) {
            try {
                consumer.close();
                logger.info("Kafka LTP consumer closed");
            } catch (Exception e) {
                logger.warn("Error closing Kafka consumer", e);
            }
        }
    }
    
    /**
     * Simple POJO for parsed LTP messages.
     */
    private static class LtpMessage {
        String symbol;
        double ltp;
        long timestampMicros;
    }
}
