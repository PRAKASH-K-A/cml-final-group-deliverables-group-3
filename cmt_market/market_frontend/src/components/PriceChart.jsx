import { useRef, useEffect, useState } from 'react';
import './PriceChart.css';

/**
 * Real-time price line chart using HTML5 Canvas.
 * Auto-scales Y axis, gradient fill, crosshair on hover.
 */
const PriceChart = ({ symbol, priceHistory, currentPrice }) => {
  const canvasRef = useRef(null);
  const containerRef = useRef(null);
  const [mousePos, setMousePos] = useState(null);
  const [dimensions, setDimensions] = useState({ width: 0, height: 0 });

  const PADDING = { top: 20, right: 70, bottom: 40, left: 20 };
  const CHART_HEIGHT = 400;

  // Resize observer
  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    const observer = new ResizeObserver((entries) => {
      const { width } = entries[0].contentRect;
      setDimensions({ width, height: CHART_HEIGHT });
    });
    observer.observe(container);
    return () => observer.disconnect();
  }, []);

  // Draw chart
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || dimensions.width === 0) return;

    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    const w = dimensions.width;
    const h = dimensions.height;

    canvas.width = w * dpr;
    canvas.height = h * dpr;
    canvas.style.width = w + 'px';
    canvas.style.height = h + 'px';
    ctx.scale(dpr, dpr);

    // Clear
    ctx.clearRect(0, 0, w, h);

    const data = priceHistory;
    if (!data || data.length < 2) {
      // Empty state
      ctx.fillStyle = '#5a6478';
      ctx.font = '14px Inter, sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText('Waiting for price data...', w / 2, h / 2);
      if (currentPrice) {
        ctx.fillStyle = '#8892a8';
        ctx.font = '12px JetBrains Mono, monospace';
        ctx.fillText(`Current: $${currentPrice.toFixed(6)}`, w / 2, h / 2 + 24);
      }
      return;
    }

    const chartW = w - PADDING.left - PADDING.right;
    const chartH = h - PADDING.top - PADDING.bottom;

    // Data ranges
    const prices = data.map(d => d.price);
    let minPrice = Math.min(...prices);
    let maxPrice = Math.max(...prices);
    const priceRange = maxPrice - minPrice;
    const pricePadding = priceRange * 0.1 || 0.01;
    minPrice -= pricePadding;
    maxPrice += pricePadding;

    const minTime = data[0].time;
    const maxTime = data[data.length - 1].time;
    const timeRange = maxTime - minTime || 1;

    const xScale = (t) => PADDING.left + ((t - minTime) / timeRange) * chartW;
    const yScale = (p) => PADDING.top + (1 - (p - minPrice) / (maxPrice - minPrice)) * chartH;

    // Grid lines
    ctx.strokeStyle = 'rgba(255,255,255,0.04)';
    ctx.lineWidth = 1;
    const numGridLines = 5;
    for (let i = 0; i <= numGridLines; i++) {
      const y = PADDING.top + (i / numGridLines) * chartH;
      ctx.beginPath();
      ctx.moveTo(PADDING.left, y);
      ctx.lineTo(w - PADDING.right, y);
      ctx.stroke();

      // Price labels
      const price = maxPrice - (i / numGridLines) * (maxPrice - minPrice);
      ctx.fillStyle = '#5a6478';
      ctx.font = '11px JetBrains Mono, monospace';
      ctx.textAlign = 'right';
      ctx.fillText(price.toFixed(4), w - 8, y + 4);
    }

    // Time labels
    ctx.fillStyle = '#5a6478';
    ctx.font = '10px JetBrains Mono, monospace';
    ctx.textAlign = 'center';
    const numTimeLabels = Math.min(6, data.length);
    for (let i = 0; i < numTimeLabels; i++) {
      const idx = Math.floor((i / (numTimeLabels - 1)) * (data.length - 1));
      const d = new Date(data[idx].time);
      const label = d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
      ctx.fillText(label, xScale(data[idx].time), h - 8);
    }

    // Gradient fill under line
    const gradient = ctx.createLinearGradient(0, PADDING.top, 0, PADDING.top + chartH);
    const isUp = data[data.length - 1].price >= data[0].price;
    if (isUp) {
      gradient.addColorStop(0, 'rgba(34, 197, 94, 0.15)');
      gradient.addColorStop(1, 'rgba(34, 197, 94, 0.0)');
    } else {
      gradient.addColorStop(0, 'rgba(239, 68, 68, 0.15)');
      gradient.addColorStop(1, 'rgba(239, 68, 68, 0.0)');
    }

    // Fill area
    ctx.beginPath();
    ctx.moveTo(xScale(data[0].time), yScale(data[0].price));
    for (let i = 1; i < data.length; i++) {
      ctx.lineTo(xScale(data[i].time), yScale(data[i].price));
    }
    ctx.lineTo(xScale(data[data.length - 1].time), PADDING.top + chartH);
    ctx.lineTo(xScale(data[0].time), PADDING.top + chartH);
    ctx.closePath();
    ctx.fillStyle = gradient;
    ctx.fill();

    // Price line
    ctx.beginPath();
    ctx.moveTo(xScale(data[0].time), yScale(data[0].price));
    for (let i = 1; i < data.length; i++) {
      ctx.lineTo(xScale(data[i].time), yScale(data[i].price));
    }
    ctx.strokeStyle = isUp ? '#22c55e' : '#ef4444';
    ctx.lineWidth = 2;
    ctx.lineJoin = 'round';
    ctx.stroke();

    // Current price dot
    const lastPoint = data[data.length - 1];
    const lastX = xScale(lastPoint.time);
    const lastY = yScale(lastPoint.price);

    // Glow
    ctx.beginPath();
    ctx.arc(lastX, lastY, 6, 0, Math.PI * 2);
    ctx.fillStyle = isUp ? 'rgba(34, 197, 94, 0.3)' : 'rgba(239, 68, 68, 0.3)';
    ctx.fill();

    // Dot
    ctx.beginPath();
    ctx.arc(lastX, lastY, 3, 0, Math.PI * 2);
    ctx.fillStyle = isUp ? '#22c55e' : '#ef4444';
    ctx.fill();

    // Crosshair on hover
    if (mousePos && mousePos.x >= PADDING.left && mousePos.x <= w - PADDING.right) {
      // Find nearest data point
      const mouseTime = minTime + ((mousePos.x - PADDING.left) / chartW) * timeRange;
      let nearestIdx = 0;
      let nearestDist = Infinity;
      for (let i = 0; i < data.length; i++) {
        const dist = Math.abs(data[i].time - mouseTime);
        if (dist < nearestDist) {
          nearestDist = dist;
          nearestIdx = i;
        }
      }

      const nearest = data[nearestIdx];
      const cx = xScale(nearest.time);
      const cy = yScale(nearest.price);

      // Vertical line
      ctx.strokeStyle = 'rgba(255,255,255,0.15)';
      ctx.lineWidth = 1;
      ctx.setLineDash([4, 4]);
      ctx.beginPath();
      ctx.moveTo(cx, PADDING.top);
      ctx.lineTo(cx, PADDING.top + chartH);
      ctx.stroke();

      // Horizontal line
      ctx.beginPath();
      ctx.moveTo(PADDING.left, cy);
      ctx.lineTo(w - PADDING.right, cy);
      ctx.stroke();
      ctx.setLineDash([]);

      // Crosshair dot
      ctx.beginPath();
      ctx.arc(cx, cy, 5, 0, Math.PI * 2);
      ctx.fillStyle = '#60a5fa';
      ctx.fill();

      // Tooltip
      const tooltipTime = new Date(nearest.time).toLocaleTimeString();
      const tooltipPrice = `$${nearest.price.toFixed(6)}`;
      ctx.fillStyle = 'rgba(17, 24, 39, 0.9)';
      ctx.strokeStyle = 'rgba(255,255,255,0.1)';
      ctx.lineWidth = 1;

      const tooltipW = 160;
      const tooltipH = 44;
      let tooltipX = cx + 12;
      if (tooltipX + tooltipW > w - PADDING.right) tooltipX = cx - tooltipW - 12;
      let tooltipY = cy - tooltipH / 2;

      ctx.beginPath();
      ctx.roundRect(tooltipX, tooltipY, tooltipW, tooltipH, 6);
      ctx.fill();
      ctx.stroke();

      ctx.fillStyle = '#e8edf5';
      ctx.font = '600 13px JetBrains Mono, monospace';
      ctx.textAlign = 'left';
      ctx.fillText(tooltipPrice, tooltipX + 10, tooltipY + 18);
      ctx.fillStyle = '#8892a8';
      ctx.font = '11px Inter, sans-serif';
      ctx.fillText(tooltipTime, tooltipX + 10, tooltipY + 34);
    }
  }, [priceHistory, dimensions, mousePos, currentPrice]);

  const handleMouseMove = (e) => {
    const rect = canvasRef.current?.getBoundingClientRect();
    if (rect) {
      setMousePos({ x: e.clientX - rect.left, y: e.clientY - rect.top });
    }
  };

  return (
    <div className="price-chart-container" ref={containerRef}>
      <div className="price-chart-header">
        <span className="price-chart-label">Price Movement</span>
        <span className="price-chart-points">{priceHistory.length} ticks</span>
      </div>
      <canvas
        ref={canvasRef}
        className="price-chart-canvas"
        onMouseMove={handleMouseMove}
        onMouseLeave={() => setMousePos(null)}
      />
    </div>
  );
};

export default PriceChart;
