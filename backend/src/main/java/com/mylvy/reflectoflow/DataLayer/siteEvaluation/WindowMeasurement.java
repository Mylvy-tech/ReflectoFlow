package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("windows")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WindowMeasurement {
    @Id
    private Integer id;
    private int siteEvaluationId;
    private String location;

    @Column("width_cm")
    private BigDecimal width;

    @Column("height_cm")
    private BigDecimal height;

    private int quantity;
    private String surfaceType;

    @Column("film_type")
    private QuoteFilmType recommendedFilm;

    private BigDecimal materialAmount;
    private String materialUnit;
}
