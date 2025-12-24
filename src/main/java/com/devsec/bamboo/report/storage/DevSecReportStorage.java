package com.devsec.bamboo.report.storage;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.bamboo.v2.build.BuildContext;
import com.atlassian.plugin.spring.scanner.annotation.imports.ComponentImport;
import com.devsec.bamboo.report.model.DevSecReport;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;

/**
 * Storage service for DevSec security reports.
 * Uses Bamboo's custom build data mechanism to persist report data.
 */
@Named
public class DevSecReportStorage {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportStorage.class);
    private static final String CUSTOM_DATA_KEY = "devsec.security.report";

    private final ResultsSummaryManager resultsSummaryManager;
    private final Gson gson;

    @Inject
    public DevSecReportStorage(@ComponentImport ResultsSummaryManager resultsSummaryManager) {
        this.resultsSummaryManager = resultsSummaryManager;
        this.gson = new GsonBuilder().setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").create();
    }

    /**
     * Stores a security report for a build context.
     */
    public void storeReport(BuildContext buildContext, DevSecReport report) {
        if (buildContext == null) {
            log.error("Cannot store report: buildContext is null");
            return;
        }
        if (report == null) {
            log.error("Cannot store report: report is null");
            return;
        }

        try {
            String reportJson = gson.toJson(report);
            log.info("Storing DevSec report for build: {} (JSON size: {} bytes)",
                    buildContext.getPlanResultKey(), reportJson.length());

            if (buildContext.getBuildResult() == null) {
                log.error("BuildResult is null for build: {}", buildContext.getPlanResultKey());
                return;
            }

            buildContext.getBuildResult().getCustomBuildData().put(CUSTOM_DATA_KEY, reportJson);
            log.info("Successfully stored DevSec report for build: {}", buildContext.getPlanResultKey());

            // Verify storage
            String stored = buildContext.getBuildResult().getCustomBuildData().get(CUSTOM_DATA_KEY);
            if (stored != null) {
                log.info("Verified: Report is in CustomBuildData (size: {} bytes)", stored.length());
            } else {
                log.error("Verification failed: Report NOT found in CustomBuildData after storing");
            }
        } catch (Exception e) {
            log.error("Failed to store DevSec report for build: {}", buildContext.getPlanResultKey(), e);
        }
    }

    /**
     * Retrieves a security report for a results summary.
     */
    @Nullable
    public DevSecReport getReport(ResultsSummary resultsSummary) {
        if (resultsSummary == null) {
            log.warn("getReport called with null resultsSummary");
            return null;
        }

        try {
            log.debug("Retrieving DevSec report for: {}", resultsSummary.getPlanResultKey());
            String reportJson = resultsSummary.getCustomBuildData().get(CUSTOM_DATA_KEY);
            if (reportJson == null || reportJson.isEmpty()) {
                log.debug("No DevSec report found for: {}", resultsSummary.getPlanResultKey());
                return null;
            }

            log.debug("Found DevSec report for: {} (size: {} bytes)",
                    resultsSummary.getPlanResultKey(), reportJson.length());
            return gson.fromJson(reportJson, DevSecReport.class);
        } catch (Exception e) {
            log.error("Failed to retrieve DevSec report for {}", resultsSummary.getPlanResultKey(), e);
            return null;
        }
    }

    /**
     * Checks if a security report exists for a results summary.
     */
    public boolean hasReport(ResultsSummary resultsSummary) {
        if (resultsSummary == null) {
            log.debug("hasReport called with null resultsSummary");
            return false;
        }

        try {
            String reportJson = resultsSummary.getCustomBuildData().get(CUSTOM_DATA_KEY);
            boolean hasReport = reportJson != null && !reportJson.isEmpty();
            log.info("hasReport check for {}: {}", resultsSummary.getPlanResultKey(), hasReport);
            return hasReport;
        } catch (Exception e) {
            log.error("Failed to check for DevSec report for: {}", resultsSummary.getPlanResultKey(), e);
            return false;
        }
    }

}
