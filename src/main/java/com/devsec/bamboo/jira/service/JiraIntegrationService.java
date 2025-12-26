package com.devsec.bamboo.jira.service;

import com.devsec.bamboo.jira.model.JiraCachedStatus;
import com.devsec.bamboo.jira.model.JiraIssueType;
import com.devsec.bamboo.jira.model.JiraProject;
import com.devsec.bamboo.report.model.DevSecFinding;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service interface for Jira integration operations.
 */
public interface JiraIntegrationService {

    /**
     * Check if Jira is linked to Bamboo via Application Links.
     */
    boolean isJiraLinked();

    /**
     * Get available Jira projects for issue creation.
     */
    List<JiraProject> getAvailableProjects();

    /**
     * Get issue types for a specific project.
     */
    List<JiraIssueType> getIssueTypes(String projectKey);

    /**
     * Create a Jira issue from a security finding.
     * Returns the created issue key (e.g., "SEC-123").
     */
    String createIssueFromFinding(
            DevSecFinding finding,
            String projectKey,
            String issueTypeId,
            String buildKey
    );

    /**
     * Get current status of a Jira issue.
     */
    @Nullable
    JiraCachedStatus getIssueStatus(String issueKey);

    /**
     * Batch fetch statuses for multiple issues.
     */
    Map<String, JiraCachedStatus> getIssueStatuses(Set<String> issueKeys);

    /**
     * Get the base URL of the linked Jira instance.
     */
    @Nullable
    String getJiraBaseUrl();
}
