package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import com.mylvy.reflectoflow.TestData;
import java.util.List;
import java.util.UUID;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {
    @Mock ProjectRepository projects;
    @Mock QuoteProjectLookup quotes;
    @Mock QuoteRequestService quoteRequests;
    @InjectMocks ProjectServiceImpl service;

    @Test
    void createsAProjectWithTheQuotesClientAndCreatedStatus() {
        var request = TestData.entity("request-23");
        request.setId(23);
        when(quotes.findByQuoteId("42")).thenReturn(Mono.just(new QuoteProjectLookup.QuoteProjectLink(42, 23)));
        when(quoteRequests.findQuoteRequest(23)).thenReturn(Mono.just(request));
        when(projects.save(any(Project.class))).thenAnswer(call -> Mono.just(call.getArgument(0, Project.class)));

        StepVerifier.create(service.createInstallationJob("42", "request-23")).verifyComplete();

        var saved = ArgumentCaptor.forClass(Project.class);
        verify(projects).save(saved.capture());
        var project = saved.getValue();
        assertThat(project.projectId()).isNotNull();
        assertThat(project.quoteId()).isEqualTo(42);
        assertThat(project.quoteRequestId()).isEqualTo(23);
        assertThat(project.status()).isEqualTo(ProjectStatus.CREATED);
    }

    @Test
    void listsCreatedProjectsWithTheirOwnClientsInQueueOrder() {
        var firstRequest = TestData.entity("request-23");
        firstRequest.setId(23);
        var secondRequest = TestData.entity("request-24");
        secondRequest.setId(24);
        secondRequest.setName("Camille Roy");
        var newer = new Project(8, UUID.randomUUID(), 43, 24, ProjectStatus.CREATED);
        var older = new Project(7, UUID.randomUUID(), 42, 23, ProjectStatus.CREATED);
        when(projects.findAllByStatusOrderByIdDesc(ProjectStatus.CREATED)).thenReturn(Flux.just(newer, older));
        when(quoteRequests.findQuoteRequests(List.of(24, 23))).thenReturn(Flux.just(firstRequest, secondRequest));

        StepVerifier.create(service.getProjectsAwaitingScheduling())
                .expectNext(new ProjectSummaryResponseModel(newer.projectId(), "8", "43",
                        "Camille Roy", secondRequest.getServiceAddress(), ProjectStatus.CREATED))
                .expectNext(new ProjectSummaryResponseModel(older.projectId(), "7", "42",
                        "Marie Tremblay", firstRequest.getServiceAddress(), ProjectStatus.CREATED))
                .verifyComplete();
    }

    @Test
    void returnsDetailsForTheRequestedCreatedProject() {
        var project = new Project(7, UUID.randomUUID(), 42, 23, ProjectStatus.CREATED);
        var request = TestData.entity("request-23");
        request.setId(23);
        when(projects.findByProjectIdAndStatus(project.projectId(), ProjectStatus.CREATED)).thenReturn(Mono.just(project));
        when(quoteRequests.findQuoteRequest(23)).thenReturn(Mono.just(request));

        StepVerifier.create(service.getProjectAwaitingScheduling(project.projectId().toString()))
                .expectNext(new ProjectSummaryResponseModel(project.projectId(), "7", "42",
                        "Marie Tremblay", request.getServiceAddress(), ProjectStatus.CREATED))
                .verifyComplete();
    }

    @Test
    void reportsAnUnknownProjectAsNotFound() {
        var id = UUID.randomUUID();
        when(projects.findByProjectIdAndStatus(id, ProjectStatus.CREATED)).thenReturn(Mono.empty());

        StepVerifier.create(service.getProjectAwaitingScheduling(id.toString()))
                .verifyError(ResourceNotFoundException.class);
    }
}
