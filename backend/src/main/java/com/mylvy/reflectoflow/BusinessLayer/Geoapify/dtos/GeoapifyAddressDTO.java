package com.mylvy.reflectoflow.BusinessLayer.Geoapify.dtos;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown=true)
public record GeoapifyAddressDTO (
        @JsonProperty("housenumber")
        String houseNumber,
        String street,

        @JsonProperty("address_line1")
        String addressLine,
        String city,
        String state,

        @JsonProperty("state_code")
        String stateCode,

        @JsonProperty("postcode")
        String postalCode,
        String formatted,

        @JsonProperty("result_type")
        String resultType
) { }
