package com.mylvy.reflectoflow.DataLayer.quote;

import java.math.BigDecimal;

public record Quote(int quoteId, BigDecimal totalAmount, String status) {
}
