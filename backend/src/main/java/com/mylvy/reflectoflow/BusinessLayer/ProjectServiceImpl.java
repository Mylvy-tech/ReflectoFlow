package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.appointment.Appointment;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentStatus;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentType;
import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectDetailsResponse;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.Project.ScheduledProjectResponse;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projects;
    private final QuoteService quotes;
    private final QuoteRequestService quoteRequests;
    private final AppointmentRepository appointments;
    private final ZoneId timeZone;

    // RFS-19 calls ProjectService from QuoteService during approval.
    public ProjectServiceImpl(ProjectRepository projects, @Lazy QuoteService quotes, QuoteRequestService quoteRequests,
                              AppointmentRepository appointments, @Value("${app.time-zone}") ZoneId timeZone) {
        this.timeZone = timeZone;
        this.appointments = appointments;
        this.projects = projects;
        this.quotes = quotes;
        this.quoteRequests = quoteRequests;
    }

    @Override
    public Mono<Void> createInstallationJob(String quoteId, String quoteRequestId) {
        return quotes.findProjectLink(quoteId)
                .flatMap(link -> quoteRequests.findQuoteRequest(link.quoteRequestId())
                        .filter(request -> request.getQuoteRequestIdentifier().getQuoteRequestId().equals(quoteRequestId))
                        .map(request -> Project.awaitingScheduling(link.quoteId(), request.getId())))
                .switchIfEmpty(Mono.error(() -> new IllegalArgumentException("Quote and Quote Request do not match")))
                .flatMap(projects::save)
                .then();
    }

    @Override
    public Mono<Project> findInstallationJob(int quoteId) {
        return projects.findByQuoteId(quoteId);
    }

    @Override
    @Transactional
    public Mono<Boolean> markScheduled(int projectId) {
        return projects.findForUpdateByIdAndStatus(projectId, ProjectStatus.CREATED)
                .map(Project::scheduled)
                .flatMap(projects::save)
                .hasElement();
    }

    @Override
    public Flux<ScheduledProjectResponse> getScheduledProjects() {
        return projects.findAllByStatusOrderByIdDesc(ProjectStatus.SCHEDULED)
                .collectMap(Project::id, Project::quoteRequestId)
                .filter(requestIds -> !requestIds.isEmpty())
                .flatMapMany(requestIds -> {
                    var ids = requestIds.values().stream().distinct().toList();
                    var slots = appointments.findAllByProjectIdInOrderByStartsAtAscProjectIdAsc(requestIds.keySet())
                            .filter(this::isScheduledInstallation);
                    return quoteRequests.findQuoteRequests(ids).collectMap(QuoteRequest::getId)
                            .flatMapMany(requests -> slots.map(slot ->
                                    scheduledSummary(slot, requests.get(requestIds.get(slot.projectId())))));
                });
    }

    @Override
    public Mono<ProjectDetailsResponse> getProjectDetails(int projectId) {
        return projects.findByIdAndStatus(projectId, ProjectStatus.CREATED)
                .switchIfEmpty(Mono.defer(() -> projects.findByIdAndStatus(projectId, ProjectStatus.SCHEDULED)))
                .flatMap(project -> quoteRequests.findQuoteRequest(project.quoteRequestId())
                        .flatMap(request -> toDetails(project, request)))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)));
    }

    private Mono<ProjectDetailsResponse> toDetails(Project project, QuoteRequest request) {
        return switch (project.status()) {
            case CREATED -> Mono.just(toSummary(project, request));
            case SCHEDULED -> appointments.findByProjectId(project.id())
                    .filter(this::isScheduledInstallation)
                    .flatMap(slot -> quotes.getInstallationMaterials(project.quoteId())
                            .map(materials -> new ScheduledProjectResponse.Details(scheduledSummary(slot, request),
                                    materials.windowCount(), materials.filmTypes())));
        };
    }

    private boolean isScheduledInstallation(Appointment appointment) {
        return appointment.appointmentType() == AppointmentType.INSTALLATION
                && appointment.status() == AppointmentStatus.SCHEDULED;
    }

    private ScheduledProjectResponse scheduledSummary(Appointment slot, QuoteRequest request) {
        return new ScheduledProjectResponse(slot.projectId(), request.getName(), request.getServiceAddress(),
                ProjectStatus.SCHEDULED, slot.startsAt().atZone(timeZone).toLocalDate(),
                slot.startsAt(), slot.endsAt(), timeZone.getId());
    }

    @Override
    public Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling() {
        return projects.findAllByStatusOrderByIdDesc(ProjectStatus.CREATED)
                .collectList()
                .filter(list -> !list.isEmpty())
                .flatMapMany(list -> {
                    var requestIds = list.stream().map(Project::quoteRequestId).distinct().toList();
                    return quoteRequests.findQuoteRequests(requestIds)
                            .collectMap(QuoteRequest::getId)
                            .flatMapMany(requests -> Flux.fromIterable(list)
                                    .map(project -> toSummary(project, requests.get(project.quoteRequestId()))));
                });
    }

    @Override
    public Mono<QuoteBreakdownResponseDTO> getProjectQuote(int projectId) {
        return projects.findByIdAndStatus(projectId, ProjectStatus.CREATED)
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)))
                .flatMap(project -> quotes.getProjectQuote(project.quoteId()));
    }

    private ProjectSummaryResponseModel toSummary(Project project, QuoteRequest request) {
        return new ProjectSummaryResponseModel(project.id(),
                Integer.toString(project.quoteId()), request.getName(), request.getServiceAddress(), project.status());
    }
}
