package com.market.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Security {
    private String symbol;
    private String securityType;  // CS = Common Stock, OP_C = Option Call, OP_P = Option Put
    private String description;
    private String underlying;    // For options, the underlying stock symbol
    private int lotSize;
}
