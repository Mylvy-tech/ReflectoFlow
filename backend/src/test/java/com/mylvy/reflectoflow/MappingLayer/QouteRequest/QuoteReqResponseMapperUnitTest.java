package com.mylvy.reflectoflow.MappingLayer.QouteRequest;


import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.NewQuoteRequestResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;
import com.mylvy.reflectoflow.TestData;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class QuoteReqResponseMapperUnitTest {

    private final QuoteReqResponseMapper mapper = Mappers.getMapper(QuoteReqResponseMapper.class);

    @Test
    void toRespondModel_mapsEveryField() {
        QuoteRequResponseModel response = mapper.toRespondModel(TestData.entity("id-1"));

        assertThat(response.getQuoteRequestId()).isEqualTo("id-1");
        assertThat(response.getStatus()).isEqualTo(QuoteRequestStatus.SUBMITTED);
        assertThat(response.getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
        assertThat(response.getName()).isEqualTo("Marie Tremblay");
        assertThat(response.getEmail()).isEqualTo("marie@example.com");
        assertThat(response.getPhone()).isEqualTo("5145551234");
        assertThat(response.getStreet()).isEqualTo("123 Rue Principale");
        assertThat(response.getCity()).isEqualTo("Chambly");
        assertThat(response.getProvince()).isEqualTo("QC");
        assertThat(response.getPostalCode()).isEqualTo("J3L 1A1");
        assertThat(response.getProjectType()).isEqualTo(RequestedProjectType.RESIDENTIAL);
        assertThat(response.getRequestedWindowCount()).isEqualTo(6);
    }

    @Test
    void toRespondModel_withoutAnAddress_leavesTheAddressFieldsEmpty() {
        QuoteRequest entity = TestData.entity("id-1");
        entity.setServiceAddress(null);

        QuoteRequResponseModel response = mapper.toRespondModel(entity);

        assertThat(response.getStreet()).isNull();
        assertThat(response.getCity()).isNull();
        assertThat(response.getProvince()).isNull();
        assertThat(response.getPostalCode()).isNull();
    }

    @Test
    void toRespondModel_withNull_returnsNull() {
        assertThat(mapper.toRespondModel(null)).isNull();
    }

    @Test
    void toNewQuoteRequestModel_mapsTheFieldsOfTheOwnerList() {
        NewQuoteRequestResponseModel response = mapper.toNewQuoteRequestModel(TestData.entity("id-1"));

        assertThat(response.getQuoteRequestId()).isEqualTo("id-1");
        assertThat(response.getName()).isEqualTo("Marie Tremblay");
        assertThat(response.getStreet()).isEqualTo("123 Rue Principale");
        assertThat(response.getCity()).isEqualTo("Chambly");
        assertThat(response.getProvince()).isEqualTo("QC");
        assertThat(response.getPostalCode()).isEqualTo("J3L 1A1");
        assertThat(response.getProjectType()).isEqualTo(RequestedProjectType.RESIDENTIAL);
        assertThat(response.getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
    }

    @Test
    void toNewQuoteRequestModel_withoutAnIdentifierOrAnAddress_leavesThoseFieldsEmpty() {
        QuoteRequest entity = TestData.entity("id-1");
        entity.setQuoteRequestIdentifier(null);
        entity.setServiceAddress(null);

        NewQuoteRequestResponseModel response = mapper.toNewQuoteRequestModel(entity);

        assertThat(response.getQuoteRequestId()).isNull();
        assertThat(response.getStreet()).isNull();
        assertThat(response.getCity()).isNull();
        assertThat(response.getProvince()).isNull();
        assertThat(response.getPostalCode()).isNull();
        assertThat(response.getName()).isEqualTo("Marie Tremblay");
    }

    @Test
    void toNewQuoteRequestModel_withNull_returnsNull() {
        assertThat(mapper.toNewQuoteRequestModel(null)).isNull();
    }

    @Test
    void entityListToRespondModel_mapsEachRequest() {
        List<QuoteRequResponseModel> responses =
                mapper.entityListToRespondModel(List.of(TestData.entity("id-1"), TestData.entity("id-2")));

        assertThat(responses).extracting(QuoteRequResponseModel::getQuoteRequestId).containsExactly("id-1", "id-2");
    }

    @Test
    void entityListToRespondModel_withNull_returnsNull() {
        assertThat(mapper.entityListToRespondModel(null)).isNull();
    }
}
