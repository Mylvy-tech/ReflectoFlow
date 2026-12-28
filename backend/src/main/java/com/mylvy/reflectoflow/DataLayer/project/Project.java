package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("projects")
public record Project(@Id Integer id, int quoteId, int quoteRequestId, ProjectStatus status) {
    public static Project awaitingScheduling(int quoteId, int quoteRequestId) {
        return new Project(null, quoteId, quoteRequestId, ProjectStatus.CREATED);
    }

    public Project scheduled() {
        return new Project(id, quoteId, quoteRequestId, ProjectStatus.SCHEDULED);
    }
}
