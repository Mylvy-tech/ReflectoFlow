package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorWorkService {

    Flux<AssignedWorkResponseModel> getAssignedWork(String clerkUserId);

    Flux<NotificationResponseModel> getNotifications(String clerkUserId);

    Mono<Void> dismissNotification(String clerkUserId, int notificationId);
}
