package com.devsec.bamboo.jira.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.jira.model.JiraIssueMapping;
import com.devsec.bamboo.jira.storage.JiraMappingStorageService;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;

/**
 * Handles auto-resolution of Jira mappings when findings disappear from successful builds.
 * JiraMappingStorageService is loaded lazily via ComponentLocator for remote agent compatibility.
 */
@Component
public class AutoResolutionService {

    private static final Logger log = LoggerFactory.getLogger(AutoResolutionService.class);

    private volatile JiraMappingStorageService mappingStorage;
    private volatile boolean serviceLookupAttempted = false;

    private JiraMappingStorageService getMappingStorage() {
        if (!serviceLookupAttempted) {
            synchronized (this) {
                if (!serviceLookupAttempted) {
                    try {
                        mappingStorage = ComponentLocator.getComponent(JiraMappingStorageService.class);
                    } catch (Exception e) {
                        log.debug("JiraMappingStorageService not available: {}", e.getMessage());
                    }
                    serviceLookupAttempted = true;
                }
            }
        }
        return mappingStorage;
    }

    /**
     * Process a build report to update mappings and clean up resolved issues.
     * Called from DevSecTask after successful scan completion.
     *
     * @param buildKey       The build key (e.g., "PROJ-PLAN-123")
     * @param report         The security report from the build
     * @param buildSuccessful Whether the build was successful
     */
    public void processSuccessfulBuild(String buildKey, DevSecReport report,
                                        boolean buildSuccessful) {
        JiraMappingStorageService storage = getMappingStorage();
        if (storage == null) {
            log.debug("Mapping storage not available, skipping auto-resolution");
            return;
        }

        if (report == null) {
            log.debug("No report to process for build: {}", buildKey);
            return;
        }

        // Get all current finding hashes
        Set<String> currentHashes = report.getUniqueFindings().stream()
                .map(DevSecFinding::getContentHash)
                .collect(Collectors.toSet());

        log.debug("Processing build {} with {} unique findings", buildKey, currentHashes.size());

        // Update lastSeenInBuildKey for existing findings
        for (String hash : currentHashes) {
            storage.updateLastSeenBuild(hash, buildKey);
        }

        // Only clean up resolved mappings if build was successful
        if (!buildSuccessful) {
            log.debug("Build not successful, skipping auto-resolution check");
            return;
        }

        // Check for resolved mappings that should be cleaned up
        List<JiraIssueMapping> resolvedMappings = storage.getResolvedMappings();

        int cleanedUp = 0;
        for (JiraIssueMapping mapping : resolvedMappings) {
            // If Jira issue is resolved (done category) AND finding not in current build
            if (mapping.isResolved() && !currentHashes.contains(mapping.getContentHash())) {

                log.info("Auto-resolving mapping for hash {} (Jira: {}) - " +
                                "issue resolved and finding no longer present in build {}",
                        mapping.getContentHash(), mapping.getJiraIssueKey(), buildKey);

                // Delete the mapping
                storage.deleteMapping(mapping.getContentHash());
                cleanedUp++;
            }
        }

        if (cleanedUp > 0) {
            log.info("Cleaned up {} resolved Jira mappings for build {}", cleanedUp, buildKey);
        }
    }
}
