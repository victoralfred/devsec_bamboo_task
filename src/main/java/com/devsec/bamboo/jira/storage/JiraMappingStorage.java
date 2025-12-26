package com.devsec.bamboo.jira.storage;

import com.atlassian.bamboo.bandana.PlanAwareBandanaContext;
import com.atlassian.bandana.BandanaManager;
import com.atlassian.plugin.spring.scanner.annotation.export.ExportAsService;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.jira.model.JiraIssueMapping;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.lang.reflect.Type;
import java.util.*;
import java.util.stream.Collectors;

/**
 * BandanaManager-based implementation of Jira mapping storage.
 * Uses global context to persist mappings across all builds.
 * BandanaManager is loaded lazily via ComponentLocator for remote agent compatibility.
 */
@Component
@ExportAsService({JiraMappingStorageService.class})
public class JiraMappingStorage implements JiraMappingStorageService {

    private static final Logger log = LoggerFactory.getLogger(JiraMappingStorage.class);
    private static final String BANDANA_KEY = "devsec.jira.mappings";
    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .create();
    private static final Type MAPPINGS_TYPE = new TypeToken<Map<String, JiraIssueMapping>>(){}.getType();

    private volatile BandanaManager bandanaManager;
    private volatile boolean serviceLookupAttempted = false;
    private final Object lock = new Object();

    /**
     * Default constructor - uses ComponentLocator for BandanaManager.
     */
    public JiraMappingStorage() {
    }

    /**
     * Constructor with explicit BandanaManager (for backward compatibility).
     */
    public JiraMappingStorage(BandanaManager bandanaManager) {
        this.bandanaManager = bandanaManager;
        this.serviceLookupAttempted = true;
    }

    private BandanaManager getBandanaManager() {
        if (!serviceLookupAttempted) {
            synchronized (this) {
                if (!serviceLookupAttempted) {
                    try {
                        bandanaManager = ComponentLocator.getComponent(BandanaManager.class);
                    } catch (Exception e) {
                        log.debug("BandanaManager not available: {}", e.getMessage());
                    }
                    serviceLookupAttempted = true;
                }
            }
        }
        return bandanaManager;
    }

    private Map<String, JiraIssueMapping> loadAllMappings() {
        BandanaManager manager = getBandanaManager();
        if (manager == null) {
            return new HashMap<>();
        }
        try {
            Object value = manager.getValue(
                    PlanAwareBandanaContext.GLOBAL_CONTEXT,
                    BANDANA_KEY
            );
            if (!(value instanceof String) || ((String) value).isEmpty()) {
                return new HashMap<>();
            }
            Map<String, JiraIssueMapping> mappings = GSON.fromJson((String) value, MAPPINGS_TYPE);
            return mappings != null ? mappings : new HashMap<>();
        } catch (Exception e) {
            log.error("Failed to load Jira mappings from Bandana", e);
            return new HashMap<>();
        }
    }

    private void saveAllMappings(Map<String, JiraIssueMapping> mappings) {
        BandanaManager manager = getBandanaManager();
        if (manager == null) {
            log.warn("BandanaManager not available, cannot save mappings");
            return;
        }
        try {
            String json = GSON.toJson(mappings);
            manager.setValue(
                    PlanAwareBandanaContext.GLOBAL_CONTEXT,
                    BANDANA_KEY,
                    json
            );
        } catch (Exception e) {
            log.error("Failed to save Jira mappings to Bandana", e);
        }
    }

    @Override
    public void saveMapping(JiraIssueMapping mapping) {
        if (mapping == null || mapping.getContentHash() == null) {
            return;
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            mappings.put(mapping.getContentHash(), mapping);
            saveAllMappings(mappings);
        }
        log.debug("Saved Jira mapping: {} -> {}", mapping.getContentHash(), mapping.getJiraIssueKey());
    }

    @Override
    @Nullable
    public JiraIssueMapping getMappingByContentHash(String contentHash) {
        if (contentHash == null) {
            return null;
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            return mappings.get(contentHash);
        }
    }

    @Override
    public Map<String, JiraIssueMapping> getMappingsForHashes(Set<String> contentHashes) {
        if (contentHashes == null || contentHashes.isEmpty()) {
            return Collections.emptyMap();
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> allMappings = loadAllMappings();
            Map<String, JiraIssueMapping> result = new HashMap<>();
            for (String hash : contentHashes) {
                JiraIssueMapping mapping = allMappings.get(hash);
                if (mapping != null) {
                    result.put(hash, mapping);
                }
            }
            return result;
        }
    }

    @Override
    public void deleteMapping(String contentHash) {
        if (contentHash == null) {
            return;
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            JiraIssueMapping removed = mappings.remove(contentHash);
            if (removed != null) {
                saveAllMappings(mappings);
                log.info("Deleted Jira mapping for hash: {} (issue: {})",
                        contentHash, removed.getJiraIssueKey());
            }
        }
    }

    @Override
    public List<JiraIssueMapping> getMappingsNeedingSync(long syncIntervalMs) {
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            return mappings.values().stream()
                    .filter(m -> m.needsStatusSync(syncIntervalMs))
                    .collect(Collectors.toList());
        }
    }

    @Override
    public void updateCachedStatus(String contentHash, String status, String statusCategory) {
        if (contentHash == null) {
            return;
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            JiraIssueMapping mapping = mappings.get(contentHash);
            if (mapping != null) {
                mapping.setJiraStatus(status);
                mapping.setJiraStatusCategory(statusCategory);
                mapping.setLastStatusSync(new Date());
                saveAllMappings(mappings);
                log.debug("Updated status for {}: {} ({})",
                        mapping.getJiraIssueKey(), status, statusCategory);
            }
        }
    }

    @Override
    public void updateLastSeenBuild(String contentHash, String buildKey) {
        if (contentHash == null || buildKey == null) {
            return;
        }
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            JiraIssueMapping mapping = mappings.get(contentHash);
            if (mapping != null) {
                mapping.setLastSeenInBuildKey(buildKey);
                saveAllMappings(mappings);
            }
        }
    }

    @Override
    public List<JiraIssueMapping> getResolvedMappings() {
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            return mappings.values().stream()
                    .filter(JiraIssueMapping::isResolved)
                    .collect(Collectors.toList());
        }
    }

    @Override
    public List<JiraIssueMapping> getAllMappings() {
        synchronized (lock) {
            Map<String, JiraIssueMapping> mappings = loadAllMappings();
            return new ArrayList<>(mappings.values());
        }
    }
}
