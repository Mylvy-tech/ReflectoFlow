package com.mylvy.reflectoflow.PresentationLayer.Project;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ScheduledProjectResponse(int projectId, String clientName, SiteAddress serviceAddress,
                                       ProjectStatus status, LocalDate scheduledDate,
                                       Instant startsAt, Instant endsAt, String timeZone) {
    public record Details(@JsonUnwrapped ScheduledProjectResponse project, long windowCount, List<String> filmTypes) implements ProjectDetailsResponse {}
}
