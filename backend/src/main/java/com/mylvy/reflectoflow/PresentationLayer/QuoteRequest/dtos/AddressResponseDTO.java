package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos;

public record AddressResponseDTO (
    String street,
    String city,
    String province,
    String postalCode,
    String formatted
) {}
