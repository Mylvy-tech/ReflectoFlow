package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.TestData;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {
    @Mock ProjectRepository projects;
    @Mock QuoteService quotes;
    @Mock QuoteRequestService quoteRequests;
    @InjectMocks ProjectServiceImpl service;

    @Test
    void createsAProjectWithTheQuotesClientAndCreatedStatus() {
        var request = TestData.entity("request-23");
        request.setId(23);
        when(quotes.findProjectLink("42")).thenReturn(Mono.just(new QuoteService.QuoteProjectLink(42, 23)));
        when(quoteRequests.findQuoteRequest(23)).thenReturn(Mono.just(request));
        when(projects.save(any(Project.class))).thenAnswer(call -> Mono.just(call.getArgument(0, Project.class)));

        StepVerifier.create(service.createInstallationJob("42", "request-23")).verifyComplete();

        var saved = ArgumentCaptor.forClass(Project.class);
        verify(projects).save(saved.capture());
        var project = saved.getValue();
        assertThat(project.quoteId()).isEqualTo(42);
        assertThat(project.quoteRequestId()).isEqualTo(23);
        assertThat(project.status()).isEqualTo(ProjectStatus.CREATED);
    }

    @Test
    void schedulesTheLockedCreatedProjectAndPreservesItsLinks() {
        var created = new Project(7, 42, 23, ProjectStatus.CREATED);
        var scheduled = new Project(7, 42, 23, ProjectStatus.SCHEDULED);
        when(projects.findForUpdateByIdAndStatus(7, ProjectStatus.CREATED)).thenReturn(Mono.just(created));
        when(projects.save(scheduled)).thenReturn(Mono.just(scheduled));

        StepVerifier.create(service.markScheduled(7)).expectNext(true).verifyComplete();
        verify(projects).save(scheduled);
    }

    @Test
    void doesNotSaveWhenProjectIsNoLongerAwaitingScheduling() {
        when(projects.findForUpdateByIdAndStatus(7, ProjectStatus.CREATED)).thenReturn(Mono.empty());

        StepVerifier.create(service.markScheduled(7)).expectNext(false).verifyComplete();
        verify(projects, never()).save(any());
    }

    @Test
    void listsCreatedProjectsWithTheirOwnClientsInQueueOrder() {
        var firstRequest = TestData.entity("request-23");
        firstRequest.setId(23);
        var secondRequest = TestData.entity("request-24");
        secondRequest.setId(24);
        secondRequest.setName("Camille Roy");
        var newer = new Project(8, 43, 24, ProjectStatus.CREATED);
        var older = new Project(7, 42, 23, ProjectStatus.CREATED);
        when(projects.findAllByStatusOrderByIdDesc(ProjectStatus.CREATED)).thenReturn(Flux.just(newer, older));
        when(quoteRequests.findQuoteRequests(List.of(24, 23))).thenReturn(Flux.just(firstRequest, secondRequest));

        StepVerifier.create(service.getProjectsAwaitingScheduling())
                .expectNext(new ProjectSummaryResponseModel(8, "43",
                        "Camille Roy", secondRequest.getServiceAddress(), ProjectStatus.CREATED))
                .expectNext(new ProjectSummaryResponseModel(7, "42",
                        "Marie Tremblay", firstRequest.getServiceAddress(), ProjectStatus.CREATED))
                .verifyComplete();
    }

    @Test
    void returnsDetailsForTheRequestedCreatedProject() {
        var request = TestData.entity("request-23");
        var project = new Project(7, 42, 23, ProjectStatus.CREATED);
        when(projects.findByIdAndStatus(7, ProjectStatus.CREATED)).thenReturn(Mono.just(project));
        when(quoteRequests.findQuoteRequest(23)).thenReturn(Mono.just(request));

        StepVerifier.create(service.getProjectDetails(7))
                .expectNext(new ProjectSummaryResponseModel(7, "42",
                        "Marie Tremblay", request.getServiceAddress(), ProjectStatus.CREATED))
                .verifyComplete();
    }

    @Test
    void reportsAnUnknownProjectAsNotFound() {
        when(projects.findByIdAndStatus(77, ProjectStatus.CREATED)).thenReturn(Mono.empty());
        when(projects.findByIdAndStatus(77, ProjectStatus.SCHEDULED)).thenReturn(Mono.empty());

        StepVerifier.create(service.getProjectDetails(77))
                .verifyError(ResourceNotFoundException.class);
    }

    @Test
    void opensTheQuoteStoredOnTheRequestedProject() {
        var details = new QuoteDetailsResponseDTO();
        details.setQuoteId(42);
        var quote = new QuoteBreakdownResponseDTO(details, List.of());
        when(projects.findByIdAndStatus(7, ProjectStatus.CREATED))
                .thenReturn(Mono.just(new Project(7, 42, 23, ProjectStatus.CREATED)));
        when(quotes.getProjectQuote(42)).thenReturn(Mono.just(quote));

        StepVerifier.create(service.getProjectQuote(7)).expectNext(quote).verifyComplete();
    }
}
