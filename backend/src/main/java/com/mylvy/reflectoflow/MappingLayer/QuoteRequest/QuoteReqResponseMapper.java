package com.mylvy.reflectoflow.MappingLayer.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.NewQuoteRequestResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;
import org.mapstruct.*;
//import org.springframework.hateoas.Link;

import java.util.List;

//import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
//import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Mapper(componentModel = "spring")
public interface QuoteReqResponseMapper {
    @Mappings({
            @Mapping(source = "quoteRequestIdentifier.quoteRequestId", target = "quoteRequestId"),
            @Mapping(source = "name", target = "name"),
            @Mapping(source = "email", target = "email"),
            @Mapping(source = "phone", target = "phone"),
            @Mapping(source = "serviceAddress.street", target = "street"),
            @Mapping(source = "serviceAddress.city", target = "city"),
            @Mapping(source = "serviceAddress.province", target = "province"),
            @Mapping(source = "serviceAddress.postalCode", target = "postalCode"),
            @Mapping(source = "status", target = "status"),
            @Mapping(source = "mainObjective", target = "mainObjective"),
            @Mapping(source = "requestedProjectType", target = "projectType"),
            @Mapping(source = "desiredFilm", target = "desiredFilm"),
            @Mapping(source = "requestedWindowCount", target = "requestedWindowCount"),
            @Mapping(source = "privacyImportance", target = "privacyImportance"),
            @Mapping(source = "projectDescription", target = "projectDescription"),
            @Mapping(source = "requestedAt", target = "requestedAt"),

    })
    QuoteRequResponseModel toRespondModel(QuoteRequest quoteRequest);

    List<QuoteRequResponseModel> entityListToRespondModel (List<QuoteRequest> quoteRequests);

    @Mappings({
            @Mapping(source = "quoteRequestIdentifier.quoteRequestId", target = "quoteRequestId"),
            @Mapping(source = "serviceAddress.street", target = "street"),
            @Mapping(source = "serviceAddress.city", target = "city"),
            @Mapping(source = "serviceAddress.province", target = "province"),
            @Mapping(source = "serviceAddress.postalCode", target = "postalCode"),
            @Mapping(source = "requestedProjectType", target = "projectType"),
    })
    NewQuoteRequestResponseModel toNewQuoteRequestModel(QuoteRequest quoteRequest);
}
