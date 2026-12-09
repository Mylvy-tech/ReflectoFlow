package com.mylvy.reflectoflow.MappingLayer.SiteEvaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class SiteEvaluationResponseMapperTest {

    private final SiteEvaluationResponseMapper mapper = Mappers.getMapper(SiteEvaluationResponseMapper.class);

    private final Subcontractor camille = new Subcontractor(
            7, "Camille Martin", "camille@example.com", "5145550100", true, null, InvitationStatus.SENT, "inv_7");

    @Test
    void assignableSubcontractor_onlyHasTheIdAndName() {
        AssignableSubcontractorResponseModel model = mapper.toAssignableSubcontractor(camille);

        assertThat(model.id()).isEqualTo(7);
        assertThat(model.fullName()).isEqualTo("Camille Martin");
    }

    @Test
    void response_takesTheRequest_theSubcontractor_andTheTimes() {
        QuoteRequest request = TestData.entity("request-1");
        request.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        Instant startsAt = Instant.parse("2026-12-15T14:00:00Z");
        Instant endsAt = Instant.parse("2026-12-15T16:00:00Z");
        SiteEvaluation evaluation = SiteEvaluation.newAssignment(42, 7, startsAt, endsAt, Instant.now());

        SiteEvaluationResponseModel response = mapper.toResponse(request, camille, evaluation);

        assertThat(response.quoteRequestId()).isEqualTo("request-1");
        assertThat(response.quoteRequestStatus()).isEqualTo(QuoteRequestStatus.EVALUATION_SCHEDULED);
        assertThat(response.subcontractorId()).isEqualTo(7);
        assertThat(response.subcontractorName()).isEqualTo("Camille Martin");
        assertThat(response.startsAt()).isEqualTo(startsAt);
        assertThat(response.endsAt()).isEqualTo(endsAt);
    }
}
