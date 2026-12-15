package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.Exceptions.Exceptions.NotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.TestData;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class QuoteRequestServiceImplTest {

    @Mock
    private QuoteRequestRepository repository;

    @Mock
    private TrackingLinkService trackingLinkService;

    // The real rollback is tested with the database in QuoteRequestTransactionTest.
    // Here the transaction just runs what it gets.
    @Mock
    private TransactionalOperator transactionalOperator;

    private QuoteRequestServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuoteRequestServiceImpl(
                repository,
                Mappers.getMapper(QuoteReqRequestMapper.class),
                Mappers.getMapper(QuoteReqResponseMapper.class),
                trackingLinkService,
                transactionalOperator);
        lenient().when(transactionalOperator.transactional(any(Mono.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        // US-27: the tracking link steps work (their own tests are in TrackingLinkServiceImplTest).
        // lenient: the "save fails" tests never reach these steps
        lenient().when(trackingLinkService.createLink(any(QuoteRequest.class))).thenReturn(Mono.just("token-1"));
        lenient().when(trackingLinkService.sendLink(any(QuoteRequest.class), any())).thenReturn(Mono.empty());
    }

    @Test
    void findQuoteRequestReturnsTheRequestForAScheduledEvaluation() {
        QuoteRequest assigned = TestData.entity("request-1", QuoteRequestStatus.EVALUATION_SCHEDULED, TestData.REQUESTED_AT);
        when(repository.findById(42)).thenReturn(Mono.just(assigned));

        StepVerifier.create(service.findQuoteRequest(42)).expectNext(assigned).verifyComplete();
    }

    @Test
    void findQuoteRequestsReturnsTheRequestsLinkedToTheEvaluations() {
        QuoteRequest assigned = TestData.entity("request-1", QuoteRequestStatus.EVALUATION_SCHEDULED, TestData.REQUESTED_AT);
        when(repository.findAllById(List.of(42))).thenReturn(Flux.just(assigned));

        StepVerifier.create(service.findQuoteRequests(List.of(42))).expectNext(assigned).verifyComplete();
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

    @Test
    void getNewQuoteRequest_returnsTheRequest_whenItIsStillNew() {
        when(repository.findQuoteRequestByQuoteRequestId("request-1"))
                .thenReturn(Mono.just(TestData.entity("request-1")));

        StepVerifier.create(service.getNewQuoteRequest("request-1"))
                .assertNext(response -> {
                    assertThat(response.getQuoteRequestId()).isEqualTo("request-1");
                    assertThat(response.getName()).isEqualTo("Marie Tremblay");
                })
                .verifyComplete();
    }

    @Test
    void getNewQuoteRequest_isNotFound_whenTheRequestIsNoLongerNew() {
        QuoteRequest assigned = TestData.entity("request-1", QuoteRequestStatus.EVALUATION_SCHEDULED, TestData.REQUESTED_AT);
        when(repository.findQuoteRequestByQuoteRequestId("request-1")).thenReturn(Mono.just(assigned));

        StepVerifier.create(service.getNewQuoteRequest("request-1"))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void getNewQuoteRequest_isNotFound_whenTheRequestDoesNotExist() {
        when(repository.findQuoteRequestByQuoteRequestId("unknown")).thenReturn(Mono.empty());

        StepVerifier.create(service.getNewQuoteRequest("unknown"))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    // ---------- getAllQuoteRequests ----------



    // ---------- getQuoteRequestById ----------



    // ---------- createQuoteRequest ----------

    @Test
    void createQuoteRequest_savesAsSubmitted_andReturnsTheResponse() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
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

        StepVerifier.create(service.createQuoteRequest(Mono.just(model), "fr")).expectNextCount(1).verifyComplete();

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

        StepVerifier.create(service.createQuoteRequest(Mono.just(model), "fr")).expectNextCount(1).verifyComplete();

        ArgumentCaptor<QuoteRequest> captor = ArgumentCaptor.forClass(QuoteRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getDesiredFilm()).isEqualTo("Frosted");
        assertThat(captor.getValue().getProjectDescription()).isEqualTo("Street-facing windows");
        assertThat(captor.getValue().getPrivacyImportance()).isEqualTo(4);
    }

    // ---------- updateQuoteRequest ----------



    // ---------- deleteQuoteRequest ----------


    // ---------- createQuoteRequest: US-27 ----------

    // Fails if the language is not saved: the email would then be in the wrong language
    @Test
    void createQuoteRequest_savesTheLanguageOfTheVisitor() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "en"))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<QuoteRequest> captor = ArgumentCaptor.forClass(QuoteRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getLanguage()).isEqualTo("en");
    }

    // Fails if no link is made or sent, if two are, if the link is made for another request,
    // or if the email does not carry the token of the saved link
    @Test
    void createQuoteRequest_createsAndSendsOneLink_forTheSavedRequest() {
        QuoteRequest saved = TestData.entity("public-1");
        when(repository.save(any(QuoteRequest.class))).thenReturn(Mono.just(saved));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("public-1"))
                .verifyComplete();

        verify(trackingLinkService).createLink(saved);
        verify(trackingLinkService).sendLink(saved, "token-1");
    }

    // Fails if a link is made or sent before the request is saved (a failed save must not send an email)
    @Test
    void createQuoteRequest_makesNoLink_whenTheSaveFails() {
        when(repository.save(any(QuoteRequest.class))).thenReturn(Mono.error(new RuntimeException("database down")));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
                .expectError(RuntimeException.class)
                .verify();

        verify(trackingLinkService, never()).createLink(any());
        verify(trackingLinkService, never()).sendLink(any(), any());
    }

    // Review of PR #8. Fails if a link that could not be saved is hidden: the Visitor would get
    // "request sent" with no link, or an email with a link that does not work could go out.
    @Test
    void createQuoteRequest_fails_andSendsNoEmail_whenTheLinkCannotBeSaved() {
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(trackingLinkService.createLink(any(QuoteRequest.class)))
                .thenReturn(Mono.error(new RuntimeException("database down")));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
                .expectError(RuntimeException.class)
                .verify();

        verify(trackingLinkService, never()).sendLink(any(), any());
    }

    // ---------- getByName / getByEmail ----------


}
