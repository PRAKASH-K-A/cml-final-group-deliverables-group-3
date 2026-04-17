import { useState, useEffect, useCallback, useRef } from 'react';

/**
 * Custom React hook for WebSocket connection to Market Data service.
 * Supports per-symbol subscribe/unsubscribe and maintains price history for charting.
 */
export const useMarketDataWebSocket = (url = 'ws://localhost:8082/market-data') => {
  const [isConnected, setIsConnected] = useState(false);
  const [marketData, setMarketData] = useState({});
  const [priceHistory, setPriceHistory] = useState({});
  const [error, setError] = useState(null);
  const wsRef = useRef(null);
  const reconnectTimeoutRef = useRef(null);
  const reconnectAttemptsRef = useRef(0);
  const isConnectingRef = useRef(false);
  
  const MAX_RECONNECT_ATTEMPTS = 10;
  const RECONNECT_INTERVAL = 3000;
  const MAX_HISTORY_POINTS = 200;
  
  const connect = useCallback(() => {
    if (isConnectingRef.current || (wsRef.current && wsRef.current.readyState === WebSocket.OPEN)) {
      return;
    }
    
    isConnectingRef.current = true;
    
    try {
      const ws = new WebSocket(url);
      
      ws.onopen = () => {
        setIsConnected(true);
        setError(null);
        reconnectAttemptsRef.current = 0;
        isConnectingRef.current = false;
      };
      
      ws.onmessage = (event) => {
        try {
          const message = JSON.parse(event.data);
          
          switch (message.type) {
            case 'CONNECTED':
              break;
              
            case 'SNAPSHOT':
            case 'UPDATE':
              if (message.data && message.data.symbol) {
                const symbol = message.data.symbol;
                const lastPrice = message.data.last;
                
                setMarketData(prev => ({
                  ...prev,
                  [symbol]: {
                    ...prev[symbol],
                    ...message.data
                  }
                }));
                
                // Append to price history for charting
                if (lastPrice !== undefined && lastPrice !== null) {
                  setPriceHistory(prev => {
                    const existing = prev[symbol] || [];
                    const newPoint = { time: Date.now(), price: lastPrice };
                    const updated = [...existing, newPoint];
                    // Cap at MAX_HISTORY_POINTS
                    if (updated.length > MAX_HISTORY_POINTS) {
                      updated.splice(0, updated.length - MAX_HISTORY_POINTS);
                    }
                    return { ...prev, [symbol]: updated };
                  });
                }
              }
              break;
              
            case 'ACK':
              break;
              
            case 'ERROR':
              setError(message.message);
              break;
          }
        } catch (err) {
          console.error('Error parsing WS message:', err);
        }
      };
      
      ws.onerror = () => {
        setError('WebSocket error');
        isConnectingRef.current = false;
      };
      
      ws.onclose = () => {
        setIsConnected(false);
        isConnectingRef.current = false;
        
        if (reconnectAttemptsRef.current < MAX_RECONNECT_ATTEMPTS) {
          reconnectAttemptsRef.current += 1;
          reconnectTimeoutRef.current = setTimeout(connect, RECONNECT_INTERVAL);
        } else {
          setError('Connection lost. Refresh to retry.');
        }
      };
      
      wsRef.current = ws;
      
    } catch (err) {
      setError(err.message);
      isConnectingRef.current = false;
    }
  }, [url]);
  
  const subscribe = useCallback((symbols) => {
    if (wsRef.current && wsRef.current.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({
        action: 'subscribe',
        symbols: Array.isArray(symbols) ? symbols : [symbols]
      }));
    }
  }, []);
  
  const unsubscribe = useCallback((symbols) => {
    if (wsRef.current && wsRef.current.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({
        action: 'unsubscribe',
        symbols: Array.isArray(symbols) ? symbols : [symbols]
      }));
    }
  }, []);
  
  const subscribeAll = useCallback(() => {
    if (wsRef.current && wsRef.current.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ action: 'subscribe_all' }));
    }
  }, []);
  
  useEffect(() => {
    connect();
    return () => {
      if (reconnectTimeoutRef.current) clearTimeout(reconnectTimeoutRef.current);
      if (wsRef.current) wsRef.current.close();
    };
  }, []);
  
  return {
    isConnected,
    marketData,
    priceHistory,
    error,
    subscribe,
    unsubscribe,
    subscribeAll,
    reconnect: connect,
  };
};
