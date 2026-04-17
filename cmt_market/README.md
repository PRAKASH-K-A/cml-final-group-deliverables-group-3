# Market Data & Options Pricing Microservice

A real-time market data and options pricing system built with Spring Boot and React. Features live price updates via WebSocket, Black-Scholes options pricing, and dual data sources (database polling + file monitoring).

## Architecture

- **Backend**: Spring Boot 3.2.0 microservice on port 8082
- **Frontend**: React 18 + Vite on port 5173
- **Database**: MySQL 8.x (trading_system)
- **WebSocket**: Real-time price streaming
- **Pricing Engine**: Black-Scholes with Greeks (Delta, Gamma, Vega)

## Features

### Backend
- ✅ WebSocket server at `ws://localhost:8082/market-data`
- ✅ Database polling (executions table, 1-second interval)
- ✅ File polling (CSV files, 5-second interval with delta processing)
- ✅ Black-Scholes options pricing with numerical stability
- ✅ In-memory price caching (ConcurrentHashMap)
- ✅ Metrics and observability (Micrometer)
- ✅ REST API endpoints (health, stats, market data)

### Frontend
- ✅ Real-time stock ticker with price changes
- ✅ Options chain with filtering (underlying, call/put)
- ✅ Connection status indicator
- ✅ Auto-reconnect WebSocket with exponential backoff
- ✅ Color-coded price movements

## Setup Instructions

### 1. Database Setup

Connect to MySQL and create the database:

```bash
mysql -u root -p
```

```sql
CREATE DATABASE IF NOT EXISTS trading_system;
USE trading_system;
```

Run the schema and sample data:

```bash
mysql -u root -p trading_system < market/src/main/resources/schema.sql
mysql -u root -p trading_system < market/src/main/resources/data.sql
```

**Note**: Default credentials are `root/root@fintech`. Update `market/src/main/resources/application.yml` if using different credentials.

### 2. Backend Setup

Navigate to the backend directory and build:

```bash
cd market
mvn clean install
```

Start the Spring Boot application:

```bash
mvn spring-boot:run
```

The backend will start on port 8082. Verify:
- REST API: http://localhost:8082/api/health
- WebSocket: ws://localhost:8082/market-data
- Actuator: http://localhost:8082/actuator/health

### 3. Frontend Setup

Navigate to the frontend directory and install dependencies:

```bash
cd market_frontend
npm install
```

Start the development server:

```bash
npm run dev
```

Access the application at http://localhost:5173

## Usage

### WebSocket Protocol

The microservice broadcasts real-time price updates via WebSocket. Connect to `ws://localhost:8082/market-data`.

#### Client Actions

**Subscribe to specific symbols:**
```json
{
  "action": "subscribe",
  "symbols": ["AAPL", "GOOGL"]
}
```

**Subscribe to all symbols:**
```json
{
  "action": "subscribe_all"
}
```

**Unsubscribe:**
```json
{
  "action": "unsubscribe",
  "symbols": ["AAPL"]
}
```

#### Server Messages

**Initial Snapshot:**
```json
{
  "type": "SNAPSHOT",
  "timestamp": "2024-01-20T10:30:00.123Z",
  "marketData": [
    {
      "symbol": "AAPL",
      "bid": 150.00,
      "offer": 150.10,
      "last": 150.05,
      "close": 149.80,
      "volume": 1000000,
      "timestamp": "2024-01-20T10:30:00Z"
    }
  ],
  "optionPrices": [
    {
      "optionSymbol": "AAPL_C_150.00_2024-03-15",
      "underlyingSymbol": "AAPL",
      "optionType": "CALL",
      "strike": 150.00,
      "expiry": "2024-03-15",
      "price": 5.25,
      "delta": 0.55,
      "gamma": 0.02,
      "vega": 0.15,
      "underlyingPrice": 150.05,
      "timestamp": "2024-01-20T10:30:00Z"
    }
  ]
}
```

**Price Update:**
```json
{
  "type": "UPDATE",
  "timestamp": "2024-01-20T10:30:01.456Z",
  "marketData": {
    "symbol": "AAPL",
    "bid": 150.20,
    "offer": 150.30,
    "last": 150.25,
    "close": 149.80,
    "volume": 1000100,
    "timestamp": "2024-01-20T10:30:01Z"
  }
}
```

### REST API Endpoints

- `GET /api/health` - Health check
- `GET /api/stats` - Market data statistics
- `GET /api/market-data` - Current market data snapshot
- `GET /api/market-data/{symbol}` - Specific symbol data
- `GET /api/options` - All option prices
- `GET /api/options/{underlying}` - Options for underlying symbol

### File Polling

Place CSV files in the configured directory (default: `market_data_files/`). The service polls every 5 seconds and processes modified files.

**CSV Format:**
```
symbol,bid,offer,last,close,volume,timestamp
AAPL,150.00,150.10,150.05,149.80,1000000,2024-01-20T10:30:00Z
GOOGL,95.50,95.60,95.55,95.20,500000,2024-01-20T10:30:00Z
```

Sample file is provided: `market_data_files/sample_market_data.csv`

## Configuration

Edit `market/src/main/resources/application.yml`:

```yaml
server:
  port: 8082

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/trading_system
    username: root
    password: root@fintech

market:
  data:
    file:
      path: market_data_files
      poll-interval-ms: 5000
    database:
      poll-interval-ms: 1000
```

## Black-Scholes Pricing

The engine computes European option prices with:
- Numerical stability (clamping extreme values)
- Minimum time to expiry handling (0.001 years)
- Greeks calculation: Delta, Gamma, Vega
- Risk-free rate: 5% (configurable via option_parameters table)

Formula:
- **Call Price**: S * N(d1) - K * e^(-r*T) * N(d2)
- **Put Price**: K * e^(-r*T) * N(-d2) - S * N(-d1)

Where:
- d1 = [ln(S/K) + (r + σ²/2)*T] / (σ*√T)
- d2 = d1 - σ*√T

## Database Schema

### Tables
- `securities` - Stock and option reference data
- `executions` - Trade executions (source for market prices)
- `option_parameters` - Strike, expiry, volatility, risk-free rate
- `failed_market_data` - Error tracking for failed price updates
- `metrics` - Performance metrics (update times, pricing times)

### Key Relationships
- Options link to underlying securities via `underlying_symbol`
- Option symbols format: `{UNDERLYING}_{TYPE}_{STRIKE}_{EXPIRY}`
- Security types: `CS` (common stock), `OP_C` (call option), `OP_P` (put option)

## Monitoring

Access Actuator endpoints at http://localhost:8082/actuator:
- `/actuator/health` - Application health
- `/actuator/metrics` - Micrometer metrics
- `/actuator/info` - Application info

Custom metrics:
- `market.data.updates` - Market data update counter
- `market.data.update.time` - Market data update latency
- `option.pricing.time` - Option pricing computation time
- `market.data.cache.size` - Current cache size
- `failed.updates.count` - Failed update counter

## Development

### Backend Tests
```bash
cd market
mvn test
```

### Frontend Build
```bash
cd market_frontend
npm run build
```

Production build outputs to `market_frontend/dist/`

### Linting
```bash
npm run lint
```

## Troubleshooting

**Backend won't start:**
- Verify MySQL is running: `mysql -u root -p`
- Check port 8082 is available: `lsof -i :8082`
- Review logs for database connection errors

**WebSocket connection fails:**
- Ensure backend is running on port 8082
- Check browser console for connection errors
- Verify firewall settings

**No price updates:**
- Check executions table has recent data: `SELECT * FROM executions ORDER BY execution_time DESC LIMIT 10;`
- Verify polling service is active in logs
- Ensure option_parameters table is populated

**Option prices showing as 0:**
- Verify option_parameters exist for the option
- Check underlying symbol has market data
- Review logs for pricing errors

## License

Proprietary - Internal Use Only
