package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

    private QuoteRequestServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuoteRequestServiceImpl(
                repository,
                Mappers.getMapper(QuoteReqRequestMapper.class),
                Mappers.getMapper(QuoteReqResponseMapper.class));
    }

    // ---------- getAllQuoteRequests ----------

    @Test
    void getAllQuoteRequests_returnsEveryRequest() {
        when(repository.findAll()).thenReturn(Flux.just(TestData.entity("id-1"), TestData.entity("id-2")));

        StepVerifier.create(service.getAllQuoteRequests())
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("id-1"))
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("id-2"))
                .verifyComplete();
    }

    @Test
    void getAllQuoteRequests_whenThereIsNone_returnsAnEmptyFlux() {
        when(repository.findAll()).thenReturn(Flux.empty());

        StepVerifier.create(service.getAllQuoteRequests()).verifyComplete();
    }

    // ---------- getQuoteRequestById ----------

    @Test
    void getQuoteRequestById_returnsTheRequest() {
        when(repository.findQuoteRequestByQuoteRequestId("id-1")).thenReturn(Mono.just(TestData.entity("id-1")));

        StepVerifier.create(service.getQuoteRequestById("id-1"))
                .assertNext(response -> {
                    assertThat(response.getQuoteRequestId()).isEqualTo("id-1");
                    assertThat(response.getName()).isEqualTo("Marie Tremblay");
                    assertThat(response.getStatus()).isEqualTo(QuoteRequestStatus.SUBMITTED);
                })
                .verifyComplete();
    }

    @Test
    void getQuoteRequestById_whenMissing_failsWithNotFound() {
        when(repository.findQuoteRequestByQuoteRequestId("missing")).thenReturn(Mono.empty());

        StepVerifier.create(service.getQuoteRequestById("missing"))
                .expectError(NotFoundException.class)
                .verify();
    }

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

    @Test
    void updateQuoteRequest_changesTheData_butKeepsIdsStatusAndDate() {
        QuoteRequest existing = TestData.entity("id-1");
        existing.setId(7);
        existing.setStatus(QuoteRequestStatus.UNDER_REVIEW);
        when(repository.findQuoteRequestByQuoteRequestId("id-1")).thenReturn(Mono.just(existing));
        when(repository.save(any(QuoteRequest.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        QuoteRequRequestModel changes = TestData.validRequestModel();
        changes.setName("Jean Gagnon");
        changes.setRequestedWindowCount(10);

        StepVerifier.create(service.updateQuoteRequest("id-1", Mono.just(changes)))
                .assertNext(response -> {
                    assertThat(response.getName()).isEqualTo("Jean Gagnon");
                    assertThat(response.getRequestedWindowCount()).isEqualTo(10);
                    assertThat(response.getStatus()).isEqualTo(QuoteRequestStatus.UNDER_REVIEW);
                    assertThat(response.getQuoteRequestId()).isEqualTo("id-1");
                })
                .verifyComplete();

        ArgumentCaptor<QuoteRequest> captor = ArgumentCaptor.forClass(QuoteRequest.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(7);
        assertThat(captor.getValue().getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
    }

    @Test
    void updateQuoteRequest_whenMissing_failsWithNotFound_andSavesNothing() {
        when(repository.findQuoteRequestByQuoteRequestId("missing")).thenReturn(Mono.empty());

        StepVerifier.create(service.updateQuoteRequest("missing", Mono.just(TestData.validRequestModel())))
                .expectError(NotFoundException.class)
                .verify();

        verify(repository, never()).save(any(QuoteRequest.class));
    }

    // ---------- deleteQuoteRequest ----------

    @Test
    void deleteQuoteRequest_deletesTheRequest() {
        QuoteRequest existing = TestData.entity("id-1");
        when(repository.findQuoteRequestByQuoteRequestId("id-1")).thenReturn(Mono.just(existing));
        when(repository.delete(existing)).thenReturn(Mono.empty());

        StepVerifier.create(service.deleteQuoteRequest("id-1")).verifyComplete();

        verify(repository).delete(existing);
    }

    @Test
    void deleteQuoteRequest_whenMissing_failsWithNotFound_andDeletesNothing() {
        when(repository.findQuoteRequestByQuoteRequestId("missing")).thenReturn(Mono.empty());

        StepVerifier.create(service.deleteQuoteRequest("missing"))
                .expectError(NotFoundException.class)
                .verify();

        verify(repository, never()).delete(any(QuoteRequest.class));
    }

    // ---------- getByName / getByEmail ----------

    @Test
    void getByName_returnsTheMatchingRequests() {
        when(repository.findAllByName("Marie Tremblay")).thenReturn(Flux.just(TestData.entity("id-1")));

        StepVerifier.create(service.getByName("Marie Tremblay"))
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("id-1"))
                .verifyComplete();
    }

    @Test
    void getByEmail_returnsTheMatchingRequests() {
        when(repository.findAllByEmail("marie@example.com")).thenReturn(Flux.just(TestData.entity("id-1")));

        StepVerifier.create(service.getByEmail("marie@example.com"))
                .assertNext(response -> assertThat(response.getQuoteRequestId()).isEqualTo("id-1"))
                .verifyComplete();
    }
}