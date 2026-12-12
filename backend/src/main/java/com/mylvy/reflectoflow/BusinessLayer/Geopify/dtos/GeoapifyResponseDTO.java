package com.mylvy.reflectoflow.BusinessLayer.Geopify.dtos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeoapifyResponseDTO (
    List<GeoapifyAddressDTO> results
) {}
