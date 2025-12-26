package com.devsec.bamboo.report.storage;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.atlassian.bamboo.bandana.PlanAwareBandanaContext;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.v2.build.BuildContext;
import com.atlassian.bandana.BandanaManager;
import com.atlassian.plugin.spring.scanner.annotation.export.ExportAsService;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.report.model.DevSecReport;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.springframework.stereotype.Component;

/**
 * Storage service for DevSec security reports.
 * Uses Bamboo's BandanaManager for persistent storage.
 * BandanaManager is loaded lazily via ComponentLocator for remote agent compatibility.
 */
@Component
@ExportAsService({DevSecReportStorageService.class})
public class DevSecReportStorage implements DevSecReportStorageService {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportStorage.class);
    private static final String BANDANA_KEY_PREFIX = "devsec.report.";
    private static final Gson GSON = new GsonBuilder().setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").create();

    private volatile BandanaManager bandanaManager;
    private volatile boolean serviceLookupAttempted = false;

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

    /**
     * Stores a security report for a build context.
     * Stores under both job-level and chain-level keys for accessibility.
     */
    @Override
    public void storeReport(BuildContext buildContext, DevSecReport report) {
        BandanaManager manager = getBandanaManager();
        if (manager == null) {
            log.warn("BandanaManager not available, cannot store report");
            return;
        }

        if (buildContext == null) {
            log.error("Cannot store report: buildContext is null");
            return;
        }
        if (report == null) {
            log.error("Cannot store report: report is null");
            return;
        }

        try {
            PlanResultKey planResultKey = buildContext.getPlanResultKey();
            String reportJson = GSON.toJson(report);

            log.info("Storing DevSec report for build: {} (JSON size: {} bytes)",
                    planResultKey, reportJson.length());

            // Store with job-level key (e.g., DP-BT-JOB1-2)
            String jobKey = BANDANA_KEY_PREFIX + planResultKey.getKey();
            manager.setValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, jobKey, reportJson);
            log.info("Stored with job key: {}", jobKey);

            // Also store with chain-level key (e.g., DP-BT-2)
            // Extract chain key by removing the job part: PROJ-PLAN-JOB1-BUILD -> PROJ-PLAN-BUILD
            String chainKey = extractChainKey(planResultKey.getKey());
            if (chainKey != null && !chainKey.equals(planResultKey.getKey())) {
                String chainBandanaKey = BANDANA_KEY_PREFIX + chainKey;
                manager.setValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, chainBandanaKey, reportJson);
                log.info("Also stored with chain key: {}", chainBandanaKey);
            }

            log.info("Successfully stored DevSec report to Bandana for build: {}", planResultKey);

        } catch (Exception e) {
            log.error("Failed to store DevSec report for build: {}", buildContext.getPlanResultKey(), e);
        }
    }

    /**
     * Extracts chain-level key from job-level key.
     * e.g., "DP-BT-JOB1-2" -> "DP-BT-2"
     */
    private String extractChainKey(String jobKey) {
        // Pattern: PROJECT-PLAN-JOBn-BUILD# or PROJECT-PLAN-BUILD#
        // We need to detect if there's a JOB part and remove it
        String[] parts = jobKey.split("-");
        if (parts.length >= 4) {
            // Check if third-to-last part looks like a job identifier (JOB1, JOB2, etc.)
            String possibleJob = parts[parts.length - 2];
            if (possibleJob.matches("(?i)JOB\\d+")) {
                // Remove the job part: reconstruct as PROJECT-PLAN-BUILD#
                StringBuilder chainKey = new StringBuilder();
                for (int i = 0; i < parts.length - 2; i++) {
                    if (i > 0) chainKey.append("-");
                    chainKey.append(parts[i]);
                }
                chainKey.append("-").append(parts[parts.length - 1]);
                return chainKey.toString();
            }
        }
        return jobKey;
    }

    /**
     * Retrieves a security report for a results summary.
     * Checks Bandana first, then falls back to CustomBuildData.
     */
    @Override
    @Nullable
    public DevSecReport getReport(ResultsSummary resultsSummary) {
        if (resultsSummary == null) {
            log.warn("getReport called with null resultsSummary");
            return null;
        }

        PlanResultKey planResultKey = resultsSummary.getPlanResultKey();
        log.debug("Retrieving DevSec report for: {}", planResultKey);

        // Try Bandana first (faster, server-side cache)
        BandanaManager manager = getBandanaManager();
        if (manager != null) {
            try {
                String bandanaKey = BANDANA_KEY_PREFIX + planResultKey.getKey();
                Object value = manager.getValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey);
                if (value instanceof String && !((String) value).isEmpty()) {
                    log.debug("Found DevSec report in Bandana for: {} (size: {} bytes)", planResultKey, ((String) value).length());
                    return GSON.fromJson((String) value, DevSecReport.class);
                }
            } catch (Exception e) {
                log.debug("Failed to retrieve from Bandana: {}", e.getMessage());
            }
        }

        // Fall back to CustomBuildData (synced from agent)
        try {
            String reportJson = resultsSummary.getCustomBuildData().get("devsec.report");
            if (reportJson != null && !reportJson.isEmpty()) {
                log.debug("Found DevSec report in CustomBuildData for: {} (size: {} bytes)", planResultKey, reportJson.length());
                return GSON.fromJson(reportJson, DevSecReport.class);
            }
        } catch (Exception e) {
            log.debug("Failed to retrieve from CustomBuildData: {}", e.getMessage());
        }

        log.debug("No DevSec report found for: {}", planResultKey);
        return null;
    }

    /**
     * Checks if a security report exists for a results summary.
     * Checks both Bandana and CustomBuildData.
     */
    @Override
    public boolean hasReport(ResultsSummary resultsSummary) {
        if (resultsSummary == null) {
            log.debug("hasReport called with null resultsSummary");
            return false;
        }

        PlanResultKey planResultKey = resultsSummary.getPlanResultKey();

        // Check Bandana first
        BandanaManager manager = getBandanaManager();
        if (manager != null) {
            try {
                String bandanaKey = BANDANA_KEY_PREFIX + planResultKey.getKey();
                Object value = manager.getValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey);
                if (value instanceof String && !((String) value).isEmpty()) {
                    log.debug("hasReport: found in Bandana for {}", planResultKey);
                    return true;
                }
            } catch (Exception e) {
                log.debug("Failed to check Bandana: {}", e.getMessage());
            }
        }

        // Check CustomBuildData
        try {
            String reportJson = resultsSummary.getCustomBuildData().get("devsec.report");
            if (reportJson != null && !reportJson.isEmpty()) {
                log.debug("hasReport: found in CustomBuildData for {}", planResultKey);
                return true;
            }
        } catch (Exception e) {
            log.debug("Failed to check CustomBuildData: {}", e.getMessage());
        }

        log.debug("hasReport: not found for {}", planResultKey);
        return false;
    }
}
