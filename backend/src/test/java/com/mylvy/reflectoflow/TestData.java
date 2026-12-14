package com.mylvy.reflectoflow;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import java.time.Instant;
import org.mapstruct.factory.Mappers;

/** Objects shared by the tests, so each test file stays short. */
public final class TestData {

    public static final Instant REQUESTED_AT = Instant.parse("2026-11-01T10:00:00Z");

    private static final QuoteReqRequestMapper REQUEST_MAPPER = Mappers.getMapper(QuoteReqRequestMapper.class);

    private TestData() {
    }

    public static SiteEvaluation assignedEvaluation(int requestId, int subcontractorId, Instant startsAt,
                                                    Instant endsAt, Instant assignedAt) {
        return new SiteEvaluation(null, requestId, subcontractorId, startsAt, endsAt, assignedAt,
                SiteEvaluationStatus.IN_PROGRESS, null, null, null, null);
    }

    /** A request with every required field and no optional field. */
    public static QuoteRequRequestModel validRequestModel() {
        QuoteRequRequestModel model = new QuoteRequRequestModel();
        model.setName("Marie Tremblay");
        model.setEmail("marie@example.com");
        model.setPhone("5145551234");
        model.setStreet("123 Rue Principale");
        model.setCity("Chambly");
        model.setProvince("QC");
        model.setPostalCode("J3L 1A1");
        model.setProjectType(RequestedProjectType.RESIDENTIAL);
        model.setRequestedWindowCount(6);
        return model;
    }

    public static QuoteRequest entity(String publicId, QuoteRequestStatus status, Instant requestedAt) {
        QuoteRequest entity = entity(publicId);
        entity.setStatus(status);
        entity.setRequestedAt(requestedAt);
        return entity;
    }

    /** An entity as it looks after being saved: SUBMITTED, in French, with a date, and the given public id. */
    public static QuoteRequest entity(String publicId) {
        QuoteRequest entity = REQUEST_MAPPER.toEntity(validRequestModel(), new QuoteRequestIdentifier(publicId));
        entity.setStatus(QuoteRequestStatus.SUBMITTED);
        entity.setRequestedAt(REQUESTED_AT);
        entity.setLanguage("fr");
        return entity;
    }
}
