
package com.mylvy.reflectoflow.DataLayer.quote;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("quote_lines")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class QuoteLine {

    @Id
    private Integer id;


    @Column("quote_id")
    private Integer quoteId;

    @Column("window_id")
    private Integer windowId;

    @Column("film_type")
    private String filmType;

    @Column("area_sqm")
    private BigDecimal areaSqm;

    @Column("price_per_sqm")
    private BigDecimal pricePerSqm;

    @Column("line_total")
    private BigDecimal lineTotal;
}
