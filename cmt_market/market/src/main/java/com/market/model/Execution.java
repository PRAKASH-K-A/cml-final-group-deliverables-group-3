package com.market.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Execution {
    private long execId;
    private long buyOrderId;
    private long sellOrderId;
    private String symbol;
    private char side;           // '1' = BUY (aggressor), '2' = SELL (aggressor)
    private int execQty;
    private double execPrice;
    private long matchTimeMicros; // Epoch microseconds
}
