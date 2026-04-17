import { useState, useCallback } from 'react';
import './App.css';
import { useMarketDataWebSocket } from './hooks/useMarketDataWebSocket';
import SearchBar from './components/SearchBar';
import StockDetail from './components/StockDetail';

function App() {
  const {
    isConnected,
    marketData,
    priceHistory,
    error,
    subscribe,
    unsubscribe,
  } = useMarketDataWebSocket();

  // View state: 'search' or 'detail'
  const [view, setView] = useState('search');
  const [selectedSymbol, setSelectedSymbol] = useState(null);

  const handleSelectStock = useCallback((symbol) => {
    setSelectedSymbol(symbol);
    setView('detail');
    // Subscribe to this symbol's WebSocket updates
    subscribe(symbol);
  }, [subscribe]);

  const handleBack = useCallback(() => {
    if (selectedSymbol) {
      unsubscribe(selectedSymbol);
    }
    setView('search');
    setSelectedSymbol(null);
  }, [selectedSymbol, unsubscribe]);

  return (
    <div className="app">
      {/* Navbar */}
      <nav className="app-navbar">
        <div className="app-brand" onClick={handleBack} title="Back to search">
          <div className="app-brand-icon">CM</div>
          <div className="app-brand-text">CMT <span>Market</span></div>
        </div>
        <div className="app-nav-status">
          <div className={`status-dot ${isConnected ? '' : 'disconnected'}`} />
          {isConnected ? 'LIVE' : 'OFFLINE'}
          {error && <span style={{ color: 'var(--price-down)', marginLeft: 8 }}>• {error}</span>}
        </div>
      </nav>

      {/* Main Content */}
      <main className="app-content">
        {view === 'search' && (
          <SearchBar onSelectStock={handleSelectStock} />
        )}
        {view === 'detail' && selectedSymbol && (
          <StockDetail
            symbol={selectedSymbol}
            marketData={marketData[selectedSymbol]}
            priceHistory={priceHistory[selectedSymbol] || []}
            onBack={handleBack}
          />
        )}
      </main>

      {/* Footer */}
      <footer className="app-footer">
        CMT Trading Engine • Market Data Terminal • {isConnected ? '● Connected' : '○ Disconnected'}
      </footer>
    </div>
  );
}

export default App;
