package com.market.repository;

import com.market.model.Security;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class SecurityRepository {
    
    private final JdbcTemplate jdbcTemplate;
    
    public SecurityRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    
    private static class SecurityRowMapper implements RowMapper<Security> {
        @Override
        public Security mapRow(ResultSet rs, int rowNum) throws SQLException {
            Security security = new Security();
            security.setSymbol(rs.getString("symbol"));
            security.setSecurityType(rs.getString("security_type"));
            security.setDescription(rs.getString("description"));
            security.setUnderlying(rs.getString("underlying"));
            security.setLotSize(rs.getInt("lot_size"));
            return security;
        }
    }
    
    public List<Security> findAll() {
        String sql = "SELECT symbol, security_type, description, underlying, lot_size FROM security_master";
        return jdbcTemplate.query(sql, new SecurityRowMapper());
    }
    
    public Optional<Security> findBySymbol(String symbol) {
        String sql = "SELECT symbol, security_type, description, underlying, lot_size FROM security_master WHERE symbol = ?";
        List<Security> results = jdbcTemplate.query(sql, new SecurityRowMapper(), symbol);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }
    
    public List<Security> findBySecurityType(String securityType) {
        String sql = "SELECT symbol, security_type, description, underlying, lot_size FROM security_master WHERE security_type = ?";
        return jdbcTemplate.query(sql, new SecurityRowMapper(), securityType);
    }
    
    public List<Security> findOptionsByUnderlying(String underlying) {
        String sql = "SELECT symbol, security_type, description, underlying, lot_size FROM security_master " +
                     "WHERE underlying = ? AND security_type LIKE 'OP_%'";
        return jdbcTemplate.query(sql, new SecurityRowMapper(), underlying);
    }
}
