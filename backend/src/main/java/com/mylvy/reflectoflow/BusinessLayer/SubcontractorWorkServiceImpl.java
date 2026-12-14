package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorWorkServiceImpl implements SubcontractorWorkService {

    private final SubcontractorRepository subcontractors;
    private final SiteEvaluationRepository siteEvaluations;
    private final WindowMeasurementRepository windows;
    private final SubcontractorNotificationRepository notifications;
    private final SubcontractorWorkResponseMapper responseMapper;
    private final BusinessDay businessDay;
    private final Clock clock;

    public SubcontractorWorkServiceImpl(SubcontractorRepository subcontractors,
                                        SiteEvaluationRepository siteEvaluations,
                                        WindowMeasurementRepository windows,
                                        SubcontractorNotificationRepository notifications,
                                        SubcontractorWorkResponseMapper responseMapper,
                                        BusinessDay businessDay,
                                        Clock clock) {
        this.subcontractors = subcontractors;
        this.siteEvaluations = siteEvaluations;
        this.windows = windows;
        this.notifications = notifications;
        this.responseMapper = responseMapper;
        this.businessDay = businessDay;
        this.clock = clock;
    }

    @Override
    public Flux<AssignedWorkResponseModel> getAssignedWork(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor -> siteEvaluations.findScheduledForSubcontractorSince(
                        SiteEvaluationStatus.IN_PROGRESS.name(), subcontractor.id(), businessDay.startOfToday()))
                .map(responseMapper::toAssignedWork);
    }

    @Override
    public Mono<AssignedWorkResponseModel> getAssignedSiteEvaluation(String clerkUserId, int siteEvaluationId) {
        return currentSubcontractor(clerkUserId)
                .flatMap(subcontractor -> siteEvaluations.findAssignedById(siteEvaluationId, subcontractor.id()))
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Assigned site evaluation not found: " + siteEvaluationId)))
                .flatMap(evaluation -> {
                    if (evaluation.status() != SiteEvaluationStatus.COMPLETED) {
                        return Mono.just(responseMapper.toAssignedDetail(evaluation, null));
                    }
                    return windows.findAllBySiteEvaluationIdOrderById(evaluation.id())
                            .collectList()
                            .map(measurements -> responseMapper.toAssignedDetail(evaluation,
                                    responseMapper.toCompletedRecord(evaluation, measurements)));
                });
    }

    @Override
    public Flux<NotificationResponseModel> getNotifications(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor -> notifications.findUnreadForSubcontractor(subcontractor.id()))
                .map(responseMapper::toNotification);
    }

    @Override
    public Mono<Void> dismissNotification(String clerkUserId, int notificationId) {
        return currentSubcontractor(clerkUserId)
                .flatMap(subcontractor -> notifications.markRead(notificationId, subcontractor.id(), clock.instant()))
                .flatMap(updated -> updated == 0
                        ? Mono.error(new ResourceNotFoundException("Notification not found: " + notificationId))
                        : Mono.empty());
    }

    @Override
    public Flux<AssignedWorkResponseModel> getCompletedWork(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor -> siteEvaluations.findCompletedForSubcontractor(subcontractor.id()))
                .map(responseMapper::toAssignedWork);
    }

    private Mono<Subcontractor> currentSubcontractor(String clerkUserId) {
        return subcontractors.findByClerkUserId(clerkUserId)
                .filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new SubcontractorAccountLinkDeniedException()));
    }
}
