-- Sample data for Market Data Microservice

-- Insert option securities into security_master
INSERT INTO security_master (symbol, security_type, description, underlying, lot_size) VALUES
('GOOG_CALL_2800_20260430', 'OP_C', 'GOOG Call Strike 2800 Exp Apr-26', 'GOOG', 100),
('GOOG_PUT_2700_20260430', 'OP_P', 'GOOG Put Strike 2700 Exp Apr-26', 'GOOG', 100),
('MSFT_CALL_380_20260331', 'OP_C', 'MSFT Call Strike 380 Exp Mar-26', 'MSFT', 100),
('MSFT_PUT_370_20260331', 'OP_P', 'MSFT Put Strike 370 Exp Mar-26', 'MSFT', 100),
('IBM_CALL_150_20260531', 'OP_C', 'IBM Call Strike 150 Exp May-26', 'IBM', 100),
('IBM_PUT_145_20260531', 'OP_P', 'IBM Put Strike 145 Exp May-26', 'IBM', 100),
('AAPL_CALL_170_20260331', 'OP_C', 'AAPL Call Strike 170 Exp Mar-26', 'AAPL', 100),
('AAPL_PUT_165_20260331', 'OP_P', 'AAPL Put Strike 165 Exp Mar-26', 'AAPL', 100),
('AAPL_CALL_175_20260430', 'OP_C', 'AAPL Call Strike 175 Exp Apr-26', 'AAPL', 100),
('AAPL_PUT_160_20260430', 'OP_P', 'AAPL Put Strike 160 Exp Apr-26', 'AAPL', 100)
ON DUPLICATE KEY UPDATE description = VALUES(description);

-- Insert option parameters for Black-Scholes computation
INSERT INTO option_parameters (symbol, underlying, strike, expiry_date, option_type, volatility, risk_free_rate) VALUES
('GOOG_CALL_2800_20260430', 'GOOG', 2800.00, '2026-04-30', 'C', 0.25, 0.05),
('GOOG_PUT_2700_20260430', 'GOOG', 2700.00, '2026-04-30', 'P', 0.25, 0.05),
('MSFT_CALL_380_20260331', 'MSFT', 380.00, '2026-03-31', 'C', 0.30, 0.05),
('MSFT_PUT_370_20260331', 'MSFT', 370.00, '2026-03-31', 'P', 0.30, 0.05),
('IBM_CALL_150_20260531', 'IBM', 150.00, '2026-05-31', 'C', 0.28, 0.05),
('IBM_PUT_145_20260531', 'IBM', 145.00, '2026-05-31', 'P', 0.28, 0.05),
('AAPL_CALL_170_20260331', 'AAPL', 170.00, '2026-03-31', 'C', 0.25, 0.05),
('AAPL_PUT_165_20260331', 'AAPL', 165.00, '2026-03-31', 'P', 0.25, 0.05),
('AAPL_CALL_175_20260430', 'AAPL', 175.00, '2026-04-30', 'C', 0.25, 0.05),
('AAPL_PUT_160_20260430', 'AAPL', 160.00, '2026-04-30', 'P', 0.25, 0.05)
ON DUPLICATE KEY UPDATE 
    strike = VALUES(strike),
    expiry_date = VALUES(expiry_date),
    volatility = VALUES(volatility),
    risk_free_rate = VALUES(risk_free_rate);

-- Insert sample executions (trades) for market data
-- These will be polled by DatabasePriceUpdateService every 1 second
-- Column names must match the executions table: exec_id, order_id, symbol, side, exec_qty, exec_price, match_time
INSERT INTO executions (exec_id, order_id, symbol, side, exec_qty, exec_price, match_time) VALUES
-- Recent GOOG trades
(UUID(), UUID(), 'GOOG', '1', 100, 2780.50, NOW() - INTERVAL 5 SECOND),
(UUID(), UUID(), 'GOOG', '2', 50, 2781.00, NOW() - INTERVAL 3 SECOND),
(UUID(), UUID(), 'GOOG', '1', 75, 2782.25, NOW() - INTERVAL 1 SECOND),

-- Recent MSFT trades  
(UUID(), UUID(), 'MSFT', '1', 200, 379.80, NOW() - INTERVAL 8 SECOND),
(UUID(), UUID(), 'MSFT', '2', 150, 380.10, NOW() - INTERVAL 4 SECOND),
(UUID(), UUID(), 'MSFT', '1', 100, 380.50, NOW() - INTERVAL 2 SECOND),

-- Recent IBM trades
(UUID(), UUID(), 'IBM', '2', 50, 148.10, NOW() - INTERVAL 6 SECOND),
(UUID(), UUID(), 'IBM', '1', 100, 148.40, NOW() - INTERVAL 2 SECOND),

-- Recent AAPL trades
(UUID(), UUID(), 'AAPL', '1', 300, 171.20, NOW() - INTERVAL 10 SECOND),
(UUID(), UUID(), 'AAPL', '2', 250, 171.50, NOW() - INTERVAL 5 SECOND),
(UUID(), UUID(), 'AAPL', '1', 150, 171.75, NOW() - INTERVAL 1 SECOND)

ON DUPLICATE KEY UPDATE exec_price = VALUES(exec_price);
