package com.devsec.bamboo.jira.storage;

import com.devsec.bamboo.jira.model.JiraIssueMapping;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service interface for Jira issue mapping persistence.
 * Stores mappings between finding content hashes and Jira issues.
 */
public interface JiraMappingStorageService {

    /**
     * Store or update a mapping.
     */
    void saveMapping(JiraIssueMapping mapping);

    /**
     * Get mapping by content hash.
     */
    @Nullable
    JiraIssueMapping getMappingByContentHash(String contentHash);

    /**
     * Get mappings for multiple content hashes (batch lookup for efficiency).
     */
    Map<String, JiraIssueMapping> getMappingsForHashes(Set<String> contentHashes);

    /**
     * Delete a mapping (used for auto-resolution cleanup).
     */
    void deleteMapping(String contentHash);

    /**
     * Get all mappings that need status sync (older than threshold).
     */
    List<JiraIssueMapping> getMappingsNeedingSync(long syncIntervalMs);

    /**
     * Update cached status for a mapping.
     */
    void updateCachedStatus(String contentHash, String status, String statusCategory);

    /**
     * Mark finding as last seen in build.
     */
    void updateLastSeenBuild(String contentHash, String buildKey);

    /**
     * Get all mappings marked as resolved in Jira.
     */
    List<JiraIssueMapping> getResolvedMappings();

    /**
     * Get all mappings (for batch operations).
     */
    List<JiraIssueMapping> getAllMappings();
}
