import { useState, useEffect, useRef } from 'react';
import './StockDetail.css';
import PriceChart from './PriceChart';
import OptionChainCalculator from './OptionChainCalculator';

const API_BASE = 'http://localhost:8082/api';

/**
 * Stock detail view: LTP display, price chart, and option chain tabs.
 */
const StockDetail = ({ symbol, marketData, priceHistory, onBack }) => {
  const [activeTab, setActiveTab] = useState('chart');
  const [ltp, setLtp] = useState(null);
  const [ltpSource, setLtpSource] = useState('');
  const [prevLtp, setPrevLtp] = useState(null);
  const [flashClass, setFlashClass] = useState('');
  const flashTimeoutRef = useRef(null);

  // Fetch initial LTP from REST API
  useEffect(() => {
    const fetchLtp = async () => {
      try {
        const res = await fetch(`${API_BASE}/stocks/${symbol}/ltp`);
        if (res.ok) {
          const data = await res.json();
          if (data.ltp !== null) {
            setLtp(data.ltp);
            setLtpSource(data.source);
          }
        }
      } catch (err) {
        console.error('Failed to fetch LTP:', err);
      }
    };
    fetchLtp();
  }, [symbol]);

  // Update LTP from WebSocket data
  useEffect(() => {
    if (marketData?.last !== undefined && marketData.last !== null) {
      const newPrice = marketData.last;
      
      if (ltp !== null && newPrice !== ltp) {
        setPrevLtp(ltp);
        // Trigger flash animation
        const direction = newPrice > ltp ? 'price-flash-up' : 'price-flash-down';
        setFlashClass(direction);
        if (flashTimeoutRef.current) clearTimeout(flashTimeoutRef.current);
        flashTimeoutRef.current = setTimeout(() => setFlashClass(''), 600);
      }
      
      setLtp(newPrice);
      setLtpSource('live');
    }
  }, [marketData?.last]);

  const priceChange = prevLtp && ltp ? ltp - prevLtp : 0;
  const priceDirection = priceChange > 0 ? 'up' : priceChange < 0 ? 'down' : 'neutral';

  return (
    <div className="stock-detail animate-fade-in">
      {/* Header */}
      <div className="sd-header">
        <button className="sd-back" onClick={onBack}>
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" width="18" height="18">
            <path d="M19 12H5M12 19l-7-7 7-7" />
          </svg>
          Back
        </button>

        <div className="sd-hero">
          <div className="sd-symbol-row">
            <h1 className="sd-symbol">{symbol}</h1>
            <span className={`sd-live-badge ${ltpSource === 'live' ? 'live' : ''}`}>
              {ltpSource === 'live' ? '● LIVE' : ltpSource === 'memory' ? '● CACHED' : '○ DB'}
            </span>
          </div>
          
          <div className={`sd-price-row ${flashClass}`}>
            <span className={`sd-price ${priceDirection}`}>
              {ltp !== null ? `$${ltp.toFixed(6)}` : '—'}
            </span>
            {priceChange !== 0 && (
              <span className={`sd-change ${priceDirection}`}>
                {priceChange > 0 ? '+' : ''}{priceChange.toFixed(6)}
              </span>
            )}
          </div>
        </div>
      </div>

      {/* Tabs */}
      <div className="sd-tabs">
        <button
          className={`sd-tab ${activeTab === 'chart' ? 'active' : ''}`}
          onClick={() => setActiveTab('chart')}
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" width="16" height="16">
            <polyline points="22,6 13.5,14.5 8.5,9.5 2,16" />
            <polyline points="16,6 22,6 22,12" />
          </svg>
          Price Chart
        </button>
        <button
          className={`sd-tab ${activeTab === 'options' ? 'active' : ''}`}
          onClick={() => setActiveTab('options')}
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" width="16" height="16">
            <rect x="3" y="3" width="18" height="18" rx="2" />
            <path d="M3 9h18M9 3v18" />
          </svg>
          Option Chain
        </button>
      </div>

      {/* Tab Content */}
      <div className="sd-tab-content">
        {activeTab === 'chart' && (
          <PriceChart symbol={symbol} priceHistory={priceHistory} currentPrice={ltp} />
        )}
        {activeTab === 'options' && (
          <OptionChainCalculator symbol={symbol} spotPrice={ltp} />
        )}
      </div>
    </div>
  );
};

export default StockDetail;
