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
        if (buildContext == null || report == null) {
            log.warn("Cannot store report: buildContext or report is null");
            return;
        }

        try {
            String reportJson = gson.toJson(report);
            buildContext.getBuildResult().getCustomBuildData().put(CUSTOM_DATA_KEY, reportJson);
            log.debug("Stored DevSec report for build: {}", buildContext.getPlanResultKey());
        } catch (Exception e) {
            log.error("Failed to store DevSec report", e);
        }
    }

    /**
     * Retrieves a security report for a results summary.
     */
    @Nullable
    public DevSecReport getReport(ResultsSummary resultsSummary) {
        if (resultsSummary == null) {
            return null;
        }

        try {
            String reportJson = resultsSummary.getCustomBuildData().get(CUSTOM_DATA_KEY);
            if (reportJson == null || reportJson.isEmpty()) {
                return null;
            }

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
            return false;
        }

        try {
            String reportJson = resultsSummary.getCustomBuildData().get(CUSTOM_DATA_KEY);
            return reportJson != null && !reportJson.isEmpty();
        } catch (Exception e) {
            log.error("Failed to check for DevSec report", e);
            return false;
        }
    }

}
