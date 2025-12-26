package com.devsec.bamboo.jira.job;

import com.atlassian.bamboo.bandana.PlanAwareBandanaContext;
import com.atlassian.bandana.BandanaManager;
import com.atlassian.plugin.spring.scanner.annotation.imports.ComponentImport;
import com.atlassian.scheduler.JobRunner;
import com.atlassian.scheduler.JobRunnerRequest;
import com.atlassian.scheduler.JobRunnerResponse;
import com.devsec.bamboo.jira.model.JiraCachedStatus;
import com.devsec.bamboo.jira.model.JiraIssueMapping;
import com.devsec.bamboo.jira.service.JiraIntegrationService;
import com.devsec.bamboo.jira.storage.JiraMappingStorage;
import com.devsec.bamboo.jira.storage.JiraMappingStorageService;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Background job that periodically syncs Jira issue statuses.
 * Runs every 5 minutes to keep cached statuses up to date.
 */
@Named("jiraStatusSyncJob")
public class JiraStatusSyncJob implements JobRunner {

    private static final Logger log = LoggerFactory.getLogger(JiraStatusSyncJob.class);

    private final JiraIntegrationService jiraService;
    private final BandanaManager bandanaManager;

    @Inject
    public JiraStatusSyncJob(
            JiraIntegrationService jiraService,
            @ComponentImport BandanaManager bandanaManager) {
        this.jiraService = jiraService;
        this.bandanaManager = bandanaManager;
    }

    @Nullable
    @Override
    public JobRunnerResponse runJob(JobRunnerRequest request) {
        log.debug("Starting Jira status sync job");

        try {
            // Check if Jira is linked
            if (!jiraService.isJiraLinked()) {
                log.debug("Jira not linked, skipping status sync");
                return JobRunnerResponse.success("Jira not linked");
            }

            // Get storage service
            JiraMappingStorageService storage = new JiraMappingStorage(bandanaManager);

            // Get mappings that need status sync (older than 5 minutes)
            List<JiraIssueMapping> mappingsToSync = storage.getMappingsNeedingSync(5);

            if (mappingsToSync.isEmpty()) {
                log.debug("No mappings need status sync");
                return JobRunnerResponse.success("No mappings to sync");
            }

            log.info("Syncing status for {} Jira issue mappings", mappingsToSync.size());

            // Get issue keys to fetch
            Set<String> issueKeys = mappingsToSync.stream()
                    .map(JiraIssueMapping::getJiraIssueKey)
                    .collect(Collectors.toSet());

            // Batch fetch statuses from Jira
            var statuses = jiraService.getIssueStatuses(issueKeys);

            int synced = 0;
            int failed = 0;

            // Update each mapping with new status
            for (JiraIssueMapping mapping : mappingsToSync) {
                JiraCachedStatus status = statuses.get(mapping.getJiraIssueKey());

                if (status != null) {
                    storage.updateCachedStatus(
                            mapping.getContentHash(),
                            status.getStatus(),
                            status.getStatusCategory()
                    );
                    synced++;
                    log.debug("Updated status for {} -> {}: {}",
                            mapping.getContentHash(),
                            mapping.getJiraIssueKey(),
                            status.getStatus());
                } else {
                    failed++;
                    log.warn("Failed to fetch status for issue: {}",
                            mapping.getJiraIssueKey());
                }
            }

            String message = String.format("Synced %d statuses, %d failed", synced, failed);
            log.info("Jira status sync completed: {}", message);

            return JobRunnerResponse.success(message);

        } catch (Exception e) {
            log.error("Error during Jira status sync", e);
            return JobRunnerResponse.failed(e);
        }
    }
}
