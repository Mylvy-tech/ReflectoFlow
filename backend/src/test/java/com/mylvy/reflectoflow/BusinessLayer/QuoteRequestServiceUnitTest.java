package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.Exceptions.Exceptions.NotFoundException;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class QuoteRequestServiceUnitTest {

    @Mock
    private QuoteRequestRepository repository;

    private QuoteRequestServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuoteRequestServiceImpl(
                repository,
                Mappers.getMapper(QuoteReqRequestMapper.class),
                Mappers.getMapper(QuoteReqResponseMapper.class));
    }

    @Test
    void getNewQuoteRequests_asksForSubmittedRequests_andKeepsTheOrderOfTheRepository() {
        when(repository.findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED))
                .thenReturn(Flux.just(TestData.entity("newest"), TestData.entity("oldest")));

        StepVerifier.create(service.getNewQuoteRequests())
                .assertNext(response -> {
                    assertThat(response.getQuoteRequestId()).isEqualTo("newest");
                    assertThat(response.getName()).isEqualTo("Marie Tremblay");
                    assertThat(response.getStreet()).isEqualTo("123 Rue Principale");
                    assertThat(response.getCity()).isEqualTo("Chambly");
                    assertThat(response.getProvince()).isEqualTo("QC");
                    assertThat(response.getPostalCode()).isEqualTo("J3L 1A1");
                    assertThat(response.getProjectType()).isEqualTo(RequestedProjectType.RESIDENTIAL);
                    assertThat(response.getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
                })
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("oldest"))
                .verifyComplete();
        verify(repository).findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED);
    }

    @Test
    void getNewQuoteRequests_withNoSubmittedRequest_returnsNothing() {
        when(repository.findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED)).thenReturn(Flux.empty());

        StepVerifier.create(service.getNewQuoteRequests()).verifyComplete();
    }

    // ---------- getAllQuoteRequests ----------



    // ---------- getQuoteRequestById ----------



    // ---------- createQuoteRequest ----------

    @Test
    void createQuoteRequest_savesAsSubmitted_andReturnsTheResponse() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel())))
                .assertNext(response -> {
                    assertThat(response.getStatus()).isEqualTo(QuoteRequestStatus.SUBMITTED);
                    assertThat(response.getQuoteRequestId()).isNotBlank();
                    assertThat(response.getRequestedAt()).isNotNull();
                    assertThat(response.getName()).isEqualTo("Marie Tremblay");
                })
                .verifyComplete();
    }

    @Test
    void createQuoteRequest_trimsTheText_andTurnsBlankOptionalTextIntoNull() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        QuoteRequRequestModel model = TestData.validRequestModel();
        model.setName("  Marie Tremblay  ");
        model.setEmail(" marie@example.com ");
        model.setStreet(" 123 Rue Principale ");
        model.setCity(" Chambly ");
        model.setProvince(" QC ");
        model.setPostalCode(" J3L 1A1 ");
        model.setDesiredFilm("   ");          // blank: the Visitor wants advice
        model.setProjectDescription(null);

        StepVerifier.create(service.createQuoteRequest(Mono.just(model))).expectNextCount(1).verifyComplete();

        ArgumentCaptor<QuoteRequest> captor = ArgumentCaptor.forClass(QuoteRequest.class);
        verify(repository).save(captor.capture());
        QuoteRequest saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Marie Tremblay");
        assertThat(saved.getEmail()).isEqualTo("marie@example.com");
        assertThat(saved.getServiceAddress().getStreet()).isEqualTo("123 Rue Principale");
        assertThat(saved.getServiceAddress().getCity()).isEqualTo("Chambly");
        assertThat(saved.getServiceAddress().getProvince()).isEqualTo("QC");
        assertThat(saved.getServiceAddress().getPostalCode()).isEqualTo("J3L 1A1");
        assertThat(saved.getDesiredFilm()).isNull();
        assertThat(saved.getProjectDescription()).isNull();
    }

    @Test
    void createQuoteRequest_keepsTheOptionalText_whenSupplied() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        QuoteRequRequestModel model = TestData.validRequestModel();
        model.setDesiredFilm(" Frosted ");
        model.setProjectDescription(" Street-facing windows ");
        model.setPrivacyImportance(4);

        StepVerifier.create(service.createQuoteRequest(Mono.just(model))).expectNextCount(1).verifyComplete();

        ArgumentCaptor<QuoteRequest> captor = ArgumentCaptor.forClass(QuoteRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getDesiredFilm()).isEqualTo("Frosted");
        assertThat(captor.getValue().getProjectDescription()).isEqualTo("Street-facing windows");
        assertThat(captor.getValue().getPrivacyImportance()).isEqualTo(4);
    }

    // ---------- updateQuoteRequest ----------



    // ---------- deleteQuoteRequest ----------


    // ---------- getByName / getByEmail ----------


}
