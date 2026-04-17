import { useState, useEffect, useCallback } from 'react';
import './OptionChainCalculator.css';

const API_BASE = 'http://localhost:8082/api';

// Hardcoded volatility
const VOLATILITY = 0.25;
const RISK_FREE_RATE = 0.05;

// Expiry options
const EXPIRY_OPTIONS = [
  { label: '7 Days', days: 7 },
  { label: '14 Days', days: 14 },
  { label: '30 Days', days: 30 },
  { label: '60 Days', days: 60 },
  { label: '90 Days', days: 90 },
  { label: '180 Days', days: 180 },
  { label: '1 Year', days: 365 },
];

/**
 * Option Chain Calculator with dropdown for time-to-expiry.
 * Sends params to the backend for server-side Black-Scholes computation.
 */
const OptionChainCalculator = ({ symbol, spotPrice }) => {
  const [expiryDays, setExpiryDays] = useState(30);
  const [chain, setChain] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  // Generate strike range around spot price
  const getStrikeParams = useCallback((price) => {
    if (!price || price <= 0) return null;

    // Determine step size based on price magnitude
    let step;
    if (price < 1) step = 0.1;
    else if (price < 10) step = 0.5;
    else if (price < 50) step = 2;
    else if (price < 200) step = 5;
    else if (price < 1000) step = 10;
    else step = 50;

    // Round to nearest step
    const center = Math.round(price / step) * step;
    const numStrikes = 10;
    const strikeMin = Math.max(step, center - numStrikes * step);
    const strikeMax = center + numStrikes * step;

    return { strikeMin, strikeMax, strikeStep: step };
  }, []);

  // Fetch option chain from backend
  const fetchChain = useCallback(async () => {
    if (!spotPrice || spotPrice <= 0) return;

    const strikeParams = getStrikeParams(spotPrice);
    if (!strikeParams) return;

    setLoading(true);
    setError(null);

    try {
      const res = await fetch(`${API_BASE}/options/calculate`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          spotPrice,
          timeToExpiryDays: expiryDays,
          volatility: VOLATILITY,
          riskFreeRate: RISK_FREE_RATE,
          ...strikeParams,
        }),
      });

      if (res.ok) {
        const data = await res.json();
        setChain(data.chain || []);
      } else {
        setError('Failed to compute option chain');
      }
    } catch (err) {
      setError('Server error: ' + err.message);
    } finally {
      setLoading(false);
    }
  }, [spotPrice, expiryDays, getStrikeParams]);

  // Recalculate when params change
  useEffect(() => {
    fetchChain();
  }, [fetchChain]);

  if (!spotPrice) {
    return (
      <div className="oc-container">
        <div className="oc-empty">Waiting for spot price to load...</div>
      </div>
    );
  }

  return (
    <div className="oc-container animate-fade-in">
      {/* Controls */}
      <div className="oc-controls">
        <div className="oc-control-group">
          <label className="oc-label">Underlying</label>
          <div className="oc-value-badge">{symbol}</div>
        </div>

        <div className="oc-control-group">
          <label className="oc-label">Spot Price</label>
          <div className="oc-value-badge mono">${spotPrice.toFixed(4)}</div>
        </div>

        <div className="oc-control-group">
          <label className="oc-label" htmlFor="expiry-select">Time to Expiry</label>
          <select
            id="expiry-select"
            className="oc-select"
            value={expiryDays}
            onChange={(e) => setExpiryDays(Number(e.target.value))}
          >
            {EXPIRY_OPTIONS.map(opt => (
              <option key={opt.days} value={opt.days}>{opt.label}</option>
            ))}
          </select>
        </div>

        <div className="oc-control-group">
          <label className="oc-label">Volatility</label>
          <div className="oc-value-badge">{(VOLATILITY * 100).toFixed(0)}%</div>
        </div>

        <div className="oc-control-group">
          <label className="oc-label">Risk-Free Rate</label>
          <div className="oc-value-badge">{(RISK_FREE_RATE * 100).toFixed(0)}%</div>
        </div>
      </div>

      {error && <div className="oc-error">{error}</div>}

      {/* Option Chain Table */}
      <div className="oc-table-wrapper">
        {loading ? (
          <div className="oc-loading">Computing option chain...</div>
        ) : (
          <table className="oc-table">
            <thead>
              <tr>
                <th colSpan="4" className="oc-th-group calls-group">CALLS</th>
                <th className="oc-th-center">STRIKE</th>
                <th colSpan="4" className="oc-th-group puts-group">PUTS</th>
              </tr>
              <tr className="oc-sub-header">
                <th>Price</th>
                <th>Delta</th>
                <th>Gamma</th>
                <th>Vega</th>
                <th></th>
                <th>Price</th>
                <th>Delta</th>
                <th>Gamma</th>
                <th>Vega</th>
              </tr>
            </thead>
            <tbody>
              {chain.map((row, idx) => (
                <tr key={idx} className={row.isATM ? 'oc-atm-row' : ''}>
                  <td className="oc-call-cell">{row.callPrice?.toFixed(4)}</td>
                  <td className="oc-call-cell dim">{row.callDelta?.toFixed(4)}</td>
                  <td className="oc-call-cell dim">{row.callGamma?.toFixed(4)}</td>
                  <td className="oc-call-cell dim">{row.callVega?.toFixed(4)}</td>
                  <td className={`oc-strike-cell ${row.isATM ? 'atm' : ''}`}>
                    {row.strike?.toFixed(2)}
                    {row.isATM && <span className="oc-atm-tag">ATM</span>}
                  </td>
                  <td className="oc-put-cell">{row.putPrice?.toFixed(4)}</td>
                  <td className="oc-put-cell dim">{row.putDelta?.toFixed(4)}</td>
                  <td className="oc-put-cell dim">{row.putGamma?.toFixed(4)}</td>
                  <td className="oc-put-cell dim">{row.putVega?.toFixed(4)}</td>
                </tr>
              ))}
              {chain.length === 0 && (
                <tr>
                  <td colSpan="9" className="oc-empty-row">No option data</td>
                </tr>
              )}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default OptionChainCalculator;
