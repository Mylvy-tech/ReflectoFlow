package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ProjectNotAssignableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.SiteEvaluation.SiteEvaluationResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class InstallationServiceImpl implements InstallationService {

    private final ProjectRepository projects;
    private final AppointmentRepository appointments;
    private final SubcontractorRepository subcontractors;
    private final SiteEvaluationResponseMapper responseMapper;

    public InstallationServiceImpl(ProjectRepository projects, AppointmentRepository appointments,
                                   SubcontractorRepository subcontractors, SiteEvaluationResponseMapper responseMapper) {
        this.projects = projects;
        this.appointments = appointments;
        this.subcontractors = subcontractors;
        this.responseMapper = responseMapper;
    }

    @Override
    public Flux<AssignableSubcontractorResponseModel> getAvailableSubcontractors(int projectId) {
        return projects.findById(projectId)
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)))
                .filter(project -> project.status() == ProjectStatus.SCHEDULED)
                .flatMap(project -> appointments.findByProjectId(projectId))
                .switchIfEmpty(Mono.error(() -> new ProjectNotAssignableException(projectId)))
                .flatMapMany(booked -> subcontractors.findAvailableFor(booked.startsAt(), booked.endsAt()))
                .map(responseMapper::toAssignableSubcontractor);
    }
}
