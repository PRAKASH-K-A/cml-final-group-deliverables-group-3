import { useState, useEffect, useRef } from 'react';
import './SearchBar.css';

const API_BASE = 'http://localhost:8082/api';

/**
 * Full-width search bar that loads all CS symbols from backend,
 * supports fuzzy filtering, and shows top results in a dropdown.
 */
const SearchBar = ({ onSelectStock }) => {
  const [stocks, setStocks] = useState([]);
  const [query, setQuery] = useState('');
  const [focused, setFocused] = useState(false);
  const [loading, setLoading] = useState(true);
  const inputRef = useRef(null);
  const containerRef = useRef(null);

  // Fetch available stocks on mount
  useEffect(() => {
    const fetchStocks = async () => {
      try {
        const res = await fetch(`${API_BASE}/stocks`);
        if (res.ok) {
          const data = await res.json();
          setStocks(data);
        }
      } catch (err) {
        console.error('Failed to fetch stocks:', err);
      } finally {
        setLoading(false);
      }
    };
    fetchStocks();
  }, []);

  // Close dropdown on outside click
  useEffect(() => {
    const handleClickOutside = (e) => {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setFocused(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Filter stocks based on query
  const filtered = stocks.filter(s => {
    if (!query) return true;
    const q = query.toUpperCase();
    return s.symbol.includes(q) || (s.description && s.description.toUpperCase().includes(q));
  }).slice(0, 8);

  const showDropdown = focused && filtered.length > 0;

  return (
    <div className="search-page animate-fade-in">
      <div className="search-hero">
        <h1 className="search-title">
          Search <span className="search-title-accent">Markets</span>
        </h1>
        <p className="search-subtitle">
          Track real-time prices, view charts, and calculate option chains
        </p>
      </div>

      <div className="search-container" ref={containerRef}>
        <div className={`search-input-wrapper ${focused ? 'focused' : ''}`}>
          <svg className="search-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
            <circle cx="11" cy="11" r="8" />
            <path d="m21 21-4.3-4.3" />
          </svg>
          <input
            ref={inputRef}
            id="search-input"
            type="text"
            className="search-input"
            placeholder="Search by symbol or company name..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onFocus={() => setFocused(true)}
            autoComplete="off"
          />
          {query && (
            <button className="search-clear" onClick={() => { setQuery(''); inputRef.current?.focus(); }}>
              ✕
            </button>
          )}
        </div>

        {showDropdown && (
          <div className="search-dropdown">
            {filtered.map((stock) => (
              <button
                key={stock.symbol}
                className="search-result"
                onClick={() => {
                  onSelectStock(stock.symbol);
                  setFocused(false);
                  setQuery('');
                }}
              >
                <div className="search-result-symbol">{stock.symbol}</div>
                <div className="search-result-desc">{stock.description}</div>
                <svg className="search-result-arrow" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path d="M5 12h14M12 5l7 7-7 7" />
                </svg>
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Quick access cards */}
      {!loading && stocks.length > 0 && (
        <div className="quick-access">
          <h3 className="quick-access-title">Available Stocks</h3>
          <div className="quick-access-grid">
            {stocks.map((stock) => (
              <button
                key={stock.symbol}
                className="quick-card"
                onClick={() => onSelectStock(stock.symbol)}
              >
                <div className="quick-card-symbol">{stock.symbol}</div>
                <div className="quick-card-name">{stock.description}</div>
              </button>
            ))}
          </div>
        </div>
      )}

      {loading && (
        <div className="search-loading">
          <div className="search-loading-dot" />
          <span>Loading symbols...</span>
        </div>
      )}
    </div>
  );
};

export default SearchBar;
