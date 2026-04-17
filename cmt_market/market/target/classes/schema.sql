-- Market Data Microservice Database Schema
-- Database: trading_system

-- Create option_parameters table for storing Black-Scholes input parameters
CREATE TABLE IF NOT EXISTS option_parameters (
    symbol VARCHAR(50) PRIMARY KEY,
    underlying VARCHAR(20) NOT NULL,
    strike DECIMAL(15, 2) NOT NULL,
    expiry_date DATE NOT NULL,
    option_type CHAR(1) NOT NULL,  -- 'C' for Call, 'P' for Put
    volatility DECIMAL(5, 4) NOT NULL,      -- e.g., 0.25 = 25%
    risk_free_rate DECIMAL(5, 4) NOT NULL,  -- e.g., 0.05 = 5%
    CONSTRAINT fk_underlying FOREIGN KEY (underlying) REFERENCES security_master(symbol)
);

-- Create index for faster lookups by underlying
CREATE INDEX IF NOT EXISTS idx_underlying ON option_parameters(underlying);

-- Create table for failed market data records (dead-letter queue)
CREATE TABLE IF NOT EXISTS failed_market_data (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255),
    line_number INT,
    raw_data TEXT,
    error_message TEXT,
    failed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create table for market data metrics
CREATE TABLE IF NOT EXISTS market_data_metrics (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    metric_name VARCHAR(100),
    metric_value DECIMAL(15, 2),
    recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
