package com.market.repository;

import com.market.model.Execution;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@Repository
public class ExecutionRepository {
    
    private final JdbcTemplate jdbcTemplate;
    
    public ExecutionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    
    private static class ExecutionRowMapper implements RowMapper<Execution> {
        @Override
        public Execution mapRow(ResultSet rs, int rowNum) throws SQLException {
            Execution execution = new Execution();
            execution.setExecId(rs.getLong("exec_id"));
            execution.setBuyOrderId(rs.getLong("buy_order_id"));
            execution.setSellOrderId(rs.getLong("sell_order_id"));
            execution.setSymbol(rs.getString("symbol"));
            execution.setSide(rs.getString("side").charAt(0));
            execution.setExecQty(rs.getInt("exec_qty"));
            execution.setExecPrice(rs.getDouble("exec_price"));
            execution.setMatchTimeMicros(rs.getLong("match_time_micros"));
            return execution;
        }
    }
    
    /**
     * Get the latest execution price and volume for each symbol (aggregated).
     * This is used to compute market prices from trades.
     */
    public List<Map<String, Object>> getLatestPricesBySymbol() {
        String sql = "SELECT symbol, " +
                     "AVG(exec_price) as avg_price, " +
                     "MIN(exec_price) as low, " +
                     "MAX(exec_price) as high, " +
                     "SUM(exec_qty) as volume, " +
                     "MAX(match_time_micros) as last_update " +
                     "FROM executions " +
                     "WHERE match_time_micros >= (UNIX_TIMESTAMP() * 1000000 - 3600000000) " +
                     "GROUP BY symbol";
        return jdbcTemplate.queryForList(sql);
    }
    
    /**
     * Get the latest single execution price for a symbol (most recent trade).
     */
    public Double getLatestPriceForSymbol(String symbol) {
        String sql = "SELECT exec_price FROM executions " +
                     "WHERE symbol = ? " +
                     "ORDER BY match_time_micros DESC LIMIT 1";
        List<Double> results = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getDouble("exec_price"), symbol);
        return results.isEmpty() ? null : results.get(0);
    }
    
    /**
     * Get all executions after a specific timestamp in microseconds (for incremental polling).
     */
    public List<Execution> findExecutionsAfter(long afterMicros) {
        String sql = "SELECT exec_id, buy_order_id, sell_order_id, symbol, side, exec_qty, exec_price, match_time_micros " +
                     "FROM executions WHERE match_time_micros > ? ORDER BY match_time_micros ASC";
        return jdbcTemplate.query(sql, new ExecutionRowMapper(), afterMicros);
    }
    
    /**
     * Get recent executions (last N records).
     */
    public List<Execution> getRecentExecutions(int limit) {
        String sql = "SELECT exec_id, buy_order_id, sell_order_id, symbol, side, exec_qty, exec_price, match_time_micros " +
                     "FROM executions ORDER BY match_time_micros DESC LIMIT ?";
        return jdbcTemplate.query(sql, new ExecutionRowMapper(), limit);
    }
}
