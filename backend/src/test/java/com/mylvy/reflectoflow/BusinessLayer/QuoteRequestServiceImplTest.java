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
class QuoteRequestServiceImplTest {

    @Mock
    private QuoteRequestRepository repository;

    @Mock
    private TrackingLinkService trackingLinkService;

    private QuoteRequestServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuoteRequestServiceImpl(
                repository,
                Mappers.getMapper(QuoteReqRequestMapper.class),
                Mappers.getMapper(QuoteReqResponseMapper.class),
                trackingLinkService);
        // US-27: the tracking link step works (its own tests are in TrackingLinkServiceImplTest)
        // lenient: the "save fails" test never reaches this step
        lenient().when(trackingLinkService.createAndSendLink(any(QuoteRequest.class))).thenReturn(Mono.empty());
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

    // Fails if no link is sent, if two are sent, or if the link is made for another request
    @Test
    void createQuoteRequest_sendsOneTrackingLink_forTheSavedRequest() {
        QuoteRequest saved = TestData.entity("public-1");
        when(repository.save(any(QuoteRequest.class))).thenReturn(Mono.just(saved));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("public-1"))
                .verifyComplete();

        verify(trackingLinkService).createAndSendLink(saved);
    }

    // Fails if the link is sent before the request is saved (a failed save must not send an email)
    @Test
    void createQuoteRequest_sendsNoLink_whenTheSaveFails() {
        when(repository.save(any(QuoteRequest.class))).thenReturn(Mono.error(new RuntimeException("database down")));

        StepVerifier.create(service.createQuoteRequest(Mono.just(TestData.validRequestModel()), "fr"))
                .expectError(RuntimeException.class)
                .verify();

        verify(trackingLinkService, never()).createAndSendLink(any());
    }

    // ---------- getByName / getByEmail ----------


}