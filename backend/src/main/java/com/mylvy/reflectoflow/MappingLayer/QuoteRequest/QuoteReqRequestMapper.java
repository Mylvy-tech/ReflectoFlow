package com.mylvy.reflectoflow.MappingLayer.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import org.mapstruct.*;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
//import org.springframework.hateoas.Link;

import java.util.List;

//import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
//import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Mapper(componentModel = "spring", imports = SiteAddress.class)
public interface QuoteReqRequestMapper {
    @Mappings({
            @Mapping(target = "id", ignore = true),
            @Mapping(expression = "java(quoteRequestIdentifier)", target = "quoteRequestIdentifier"),
            @Mapping(source = "requestModel.name", target = "name"),
            @Mapping(source = "requestModel.email", target = "email"),
            @Mapping(source = "requestModel.phone", target = "phone"),

            // Business rules: the service sets these two
            @Mapping(target = "status", ignore = true),
            @Mapping(target = "requestedAt", ignore = true),
            // Comes from the Accept-Language header, not from the body: the service sets it
            @Mapping(target = "language", ignore = true),

            @Mapping(target = "serviceAddress",
                    expression = "java(new SiteAddress(requestModel.getStreet()," +
                            " requestModel.getCity(), " +
                            "requestModel.getProvince()," +
                            " requestModel.getPostalCode()))"),




            @Mapping(source = "requestModel.mainObjective", target = "mainObjective"),
            @Mapping(source = "requestModel.projectType", target = "requestedProjectType"),
            @Mapping(source = "requestModel.desiredFilm", target = "desiredFilm"),
            @Mapping(source = "requestModel.requestedWindowCount", target = "requestedWindowCount"),
            @Mapping(source = "requestModel.privacyImportance", target = "privacyImportance"),
            @Mapping(source = "requestModel.projectDescription", target = "projectDescription"),

    })
    QuoteRequest toEntity(QuoteRequRequestModel requestModel, QuoteRequestIdentifier quoteRequestIdentifier);
}
