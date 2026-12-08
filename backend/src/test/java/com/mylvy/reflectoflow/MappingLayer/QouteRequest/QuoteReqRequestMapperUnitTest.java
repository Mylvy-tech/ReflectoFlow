package com.mylvy.reflectoflow.MappingLayer.QouteRequest;


import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestObjective;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.TestData;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class QuoteReqRequestMapperUnitTest {

    private final QuoteReqRequestMapper mapper = Mappers.getMapper(QuoteReqRequestMapper.class);

    @Test
    void toEntity_mapsEveryField_andBuildsTheAddress() {
        QuoteRequRequestModel model = TestData.validRequestModel();
        model.setMainObjective(QuoteRequestObjective.PRIVACY);
        model.setDesiredFilm("Frosted");
        model.setPrivacyImportance(4);
        model.setProjectDescription("Street-facing windows");

        QuoteRequest entity = mapper.toEntity(model, new QuoteRequestIdentifier("abc-123"));

        assertThat(entity.getName()).isEqualTo("Marie Tremblay");
        assertThat(entity.getEmail()).isEqualTo("marie@example.com");
        assertThat(entity.getPhone()).isEqualTo("5145551234");
        assertThat(entity.getServiceAddress().getStreet()).isEqualTo("123 Rue Principale");
        assertThat(entity.getServiceAddress().getCity()).isEqualTo("Chambly");
        assertThat(entity.getServiceAddress().getProvince()).isEqualTo("QC");
        assertThat(entity.getServiceAddress().getPostalCode()).isEqualTo("J3L 1A1");
        assertThat(entity.getRequestedWindowCount()).isEqualTo(6);
        assertThat(entity.getMainObjective()).isEqualTo(QuoteRequestObjective.PRIVACY);
        assertThat(entity.getDesiredFilm()).isEqualTo("Frosted");
        assertThat(entity.getPrivacyImportance()).isEqualTo(4);
        assertThat(entity.getProjectDescription()).isEqualTo("Street-facing windows");
        // the identifier comes from the caller, and the service sets the rest
        assertThat(entity.getQuoteRequestIdentifier().getQuoteRequestId()).isEqualTo("abc-123");
        assertThat(entity.getId()).isNull();
        assertThat(entity.getStatus()).isNull();
        assertThat(entity.getRequestedAt()).isNull();
    }

    @Test
    void toEntity_withNothing_returnsNull() {
        assertThat(mapper.toEntity(null, null)).isNull();
    }
}
