package com.mylvy.reflectoflow.DataLayer.project;

import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("projects")
public record Project(@Id Integer id, UUID projectId, int quoteId, int quoteRequestId, ProjectStatus status) {
    public static Project awaitingScheduling(int quoteId, int quoteRequestId) {
        return new Project(null, UUID.randomUUID(), quoteId, quoteRequestId, ProjectStatus.CREATED);
    }
}
