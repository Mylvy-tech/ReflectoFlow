package com.mylvy.reflectoflow.MappingLayer.quotePricing;

import com.mylvy.reflectoflow.DataLayer.quotePricing.LabourRate;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring")
public interface LabourRateResponseMapper {

    @Mappings({
            @Mapping(source = "labourRateIdentifier.labourRateId", target = "labourRateId"),
            @Mapping(source = "hourlyRate", target = "hourlyRate")
    })
    LabourRateResponseDTO toResponseDTO(LabourRate labourRate);
}