package com.mylvy.reflectoflow.MappingLayer.Subcontractor;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.PresentationLayer.Subcontractor.SubcontractorAccountLinkResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.Subcontractor.SubcontractorResponseDTO;
import com.mylvy.reflectoflow.util.EntityModelUtil;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring", uses = EntityModelUtil.class)
public interface SubcontractorResponseMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "fullName", target = "fullName"),
            @Mapping(source = "email", target = "email"),
            @Mapping(source = "phone", target = "phone"),
            @Mapping(source = "active", target = "status", qualifiedByName = "subcontractorStatus"),
            @Mapping(source = "invitationStatus", target = "invitationStatus"),
            @Mapping(target = "accountLinked", expression = "java(subcontractor.clerkUserId() != null)")
    })
    SubcontractorResponseDTO toResponse(Subcontractor subcontractor);

    @Mapping(target = "accountLinked", constant = "true")
    SubcontractorAccountLinkResponseDTO toAccountLinkResponse(Subcontractor subcontractor);
}
