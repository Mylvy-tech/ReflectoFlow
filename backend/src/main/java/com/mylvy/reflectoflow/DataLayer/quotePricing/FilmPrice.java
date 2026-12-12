package com.mylvy.reflectoflow.DataLayer.quotePricing;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Table("film_prices")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FilmPrice {
    @Id
    private Integer id;

    @Embedded.Nullable
    private FilmPriceIdentifier filmPriceIdentifier;

    @Column("film_type")
    private String filmType;

    @Column("price_per_sqm")
    private BigDecimal pricePerSqm;

    @Column("updated_at")
    private Instant updatedAt;


}
