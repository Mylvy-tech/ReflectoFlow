package com.mylvy.reflectoflow.MappingLayer.Subcontractor;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.PresentationLayer.Subcontractor.SubcontractorRequestDTO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring")
public interface SubcontractorRequestMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mappings({
            @Mapping(target = "id", ignore = true),
            @Mapping(source = "requestModel.fullName", target = "fullName"),
            @Mapping(source = "requestModel.email", target = "email"),
            @Mapping(source = "requestModel.phone", target = "phone"),

            // The service sets the roster and invitation state.
            @Mapping(target = "active", ignore = true),
            @Mapping(target = "invitationStatus", ignore = true),
            @Mapping(target = "clerkUserId", ignore = true),
            @Mapping(target = "clerkInvitationId", ignore = true)
    })
    Subcontractor toEntity(SubcontractorRequestDTO requestModel);
}
