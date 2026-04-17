package com.market.websocket;

import com.google.gson.*;
import com.market.metrics.MarketDataMetrics;
import com.market.model.MarketData;
import com.market.store.MarketDataStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.lang.reflect.Type;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket handler for market data subscriptions.
 * Clients can subscribe to specific symbols or all symbols.
 */
@Component
public class MarketDataWebSocketHandler extends TextWebSocketHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(MarketDataWebSocketHandler.class);
    
    private final MarketDataStore marketDataStore;
    private final MarketDataMetrics metrics;
    private final Gson gson;
    
    // Track subscriptions per session
    private final ConcurrentHashMap<String, Set<String>> sessionSubscriptions = new ConcurrentHashMap<>();
    
    // Track all active sessions
    private final ConcurrentHashMap<String, WebSocketSession> activeSessions = new ConcurrentHashMap<>();
    
    public MarketDataWebSocketHandler(MarketDataStore marketDataStore, MarketDataMetrics metrics) {
        this.marketDataStore = marketDataStore;
        this.metrics = metrics;
        
        // Configure Gson with custom Instant adapter for Java 17+ compatibility
        this.gson = new GsonBuilder()
                .registerTypeAdapter(Instant.class, new InstantAdapter())
                .create();
    }
    
    /**
     * Custom Gson TypeAdapter for java.time.Instant serialization.
     */
    private static class InstantAdapter implements JsonSerializer<Instant>, JsonDeserializer<Instant> {
        private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_INSTANT;
        
        @Override
        public JsonElement serialize(Instant src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(FORMATTER.format(src));
        }
        
        @Override
        public Instant deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) 
                throws JsonParseException {
            return Instant.parse(json.getAsString());
        }
    }
    
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String sessionId = session.getId();
        activeSessions.put(sessionId, session);
        sessionSubscriptions.put(sessionId, ConcurrentHashMap.newKeySet());
        metrics.setActiveWebSocketConnections(activeSessions.size());
        logger.info("WebSocket connection established: {}", sessionId);
        
        // Send welcome message
        try {
            if (session.isOpen()) {
                JsonObject welcome = new JsonObject();
                welcome.addProperty("type", "CONNECTED");
                welcome.addProperty("message", "Market Data WebSocket Server");
                welcome.addProperty("sessionId", sessionId);
                session.sendMessage(new TextMessage(gson.toJson(welcome)));
            }
        } catch (IOException e) {
            logger.warn("Could not send welcome message to session {}", sessionId);
        }
    }
    
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        logger.info("Received WebSocket message from {}: {}", session.getId(), payload);
        
        try {
            JsonObject request = gson.fromJson(payload, JsonObject.class);
            String action = request.get("action").getAsString();
            
            switch (action.toLowerCase()) {
                case "subscribe":
                    handleSubscribe(session, request);
                    break;
                case "unsubscribe":
                    handleUnsubscribe(session, request);
                    break;
                case "subscribe_all":
                    handleSubscribeAll(session);
                    break;
                case "unsubscribe_all":
                    handleUnsubscribeAll(session);
                    break;
                default:
                    sendError(session, "Unknown action: " + action);
            }
        } catch (Exception e) {
            logger.error("Error handling message", e);
            sendError(session, "Invalid message format: " + e.getMessage());
        }
    }
    
    private void handleSubscribe(WebSocketSession session, JsonObject request) throws IOException {
        String sessionId = session.getId();
        Set<String> subscriptions = sessionSubscriptions.get(sessionId);
        
        if (request.has("symbols") && request.get("symbols").isJsonArray()) {
            request.getAsJsonArray("symbols").forEach(symbol -> {
                String sym = symbol.getAsString();
                subscriptions.add(sym);
                logger.info("Session {} subscribed to {}", sessionId, sym);
                
                // Send snapshot immediately
                sendSnapshot(session, sym);
            });
            
            sendAck(session, "Subscribed to " + subscriptions.size() + " symbols");
        } else {
            sendError(session, "Missing 'symbols' array in subscribe request");
        }
    }
    
    private void handleUnsubscribe(WebSocketSession session, JsonObject request) throws IOException {
        String sessionId = session.getId();
        Set<String> subscriptions = sessionSubscriptions.get(sessionId);
        
        if (request.has("symbols") && request.get("symbols").isJsonArray()) {
            request.getAsJsonArray("symbols").forEach(symbol -> {
                String sym = symbol.getAsString();
                subscriptions.remove(sym);
                logger.info("Session {} unsubscribed from {}", sessionId, sym);
            });
            
            sendAck(session, "Unsubscribed from specified symbols");
        }
    }
    
    private void handleSubscribeAll(WebSocketSession session) throws IOException {
        String sessionId = session.getId();
        Set<String> subscriptions = sessionSubscriptions.get(sessionId);
        
        List<String> allSymbols = marketDataStore.getAllSymbols();
        subscriptions.addAll(allSymbols);
        
        int snapshotsSent = 0;
        for (String sym : allSymbols) {
            if (sendSnapshot(session, sym)) snapshotsSent++;
        }
        
        sendAck(session, "Subscribed to all symbols (" + subscriptions.size() + " total, " + snapshotsSent + " snapshots sent)");
    }
    
    private void handleUnsubscribeAll(WebSocketSession session) throws IOException {
        String sessionId = session.getId();
        sessionSubscriptions.get(sessionId).clear();
        sendAck(session, "Unsubscribed from all symbols");
    }
    
    /**
     * Send snapshot of current market data for a symbol.
     */
    private boolean sendSnapshot(WebSocketSession session, String symbol) {
        try {
            MarketData marketData = marketDataStore.get(symbol);
            if (marketData != null) {
                JsonObject snapshot = new JsonObject();
                snapshot.addProperty("type", "SNAPSHOT");
                
                JsonObject data = gson.toJsonTree(marketData).getAsJsonObject();
                snapshot.add("data", data);
                
                session.sendMessage(new TextMessage(gson.toJson(snapshot)));
                return true;
            }
            return false;
        } catch (IOException e) {
            logger.error("Error sending snapshot for {}", symbol, e);
            return false;
        }
    }
    
    /**
     * Broadcast market data update to subscribed clients.
     */
    public void broadcastMarketDataUpdate(String symbol, MarketData data) {
        JsonObject update = new JsonObject();
        update.addProperty("type", "UPDATE");
        update.add("data", gson.toJsonTree(data));
        
        String message = gson.toJson(update);
        broadcastToSubscribers(symbol, message);
        metrics.incrementWebSocketBroadcasts();
    }
    
    /**
     * Broadcast message to all sessions subscribed to a symbol.
     */
    private void broadcastToSubscribers(String symbol, String message) {
        for (Map.Entry<String, WebSocketSession> entry : activeSessions.entrySet()) {
            String sessionId = entry.getKey();
            WebSocketSession session = entry.getValue();
            
            if (session.isOpen() && sessionSubscriptions.get(sessionId).contains(symbol)) {
                try {
                    session.sendMessage(new TextMessage(message));
                } catch (IOException e) {
                    logger.error("Error sending update to session {}", sessionId, e);
                }
            }
        }
    }
    
    private void sendAck(WebSocketSession session, String message) throws IOException {
        JsonObject ack = new JsonObject();
        ack.addProperty("type", "ACK");
        ack.addProperty("message", message);
        session.sendMessage(new TextMessage(gson.toJson(ack)));
    }
    
    private void sendError(WebSocketSession session, String error) throws IOException {
        JsonObject errorMsg = new JsonObject();
        errorMsg.addProperty("type", "ERROR");
        errorMsg.addProperty("message", error);
        session.sendMessage(new TextMessage(gson.toJson(errorMsg)));
    }
    
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String sessionId = session.getId();
        activeSessions.remove(sessionId);
        sessionSubscriptions.remove(sessionId);
        metrics.setActiveWebSocketConnections(activeSessions.size());
        metrics.setTotalSubscriptions(getTotalSubscriptions());
    }
    
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        logger.error("WebSocket transport error for session {}", session.getId(), exception);
    }
    
    public int getActiveConnectionCount() {
        return activeSessions.size();
    }
    
    public int getTotalSubscriptions() {
        return sessionSubscriptions.values().stream()
                .mapToInt(Set::size)
                .sum();
    }
}
