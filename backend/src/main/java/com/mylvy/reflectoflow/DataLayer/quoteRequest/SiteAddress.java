package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;

@Getter
public class SiteAddress {
    @Column("street")
    private String street;

    @Column("city")
    private String city;

    @Column("province")
    private String province;

    @Column("postal_code")
    private String postalCode;


    public SiteAddress(String street, String city, String province, String postalCode) {
        this.street = street;
        this.city = city;
        this.province = province;
        this.postalCode = postalCode;
    }

    public SiteAddress() {
        // Default constructor for JPA
    }
}
