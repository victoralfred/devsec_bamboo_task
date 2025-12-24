package com.devsec.bamboo.report.storage;

import com.atlassian.bamboo.bandana.PlanAwareBandanaContext;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.v2.build.BuildContext;
import com.atlassian.bandana.BandanaManager;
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
 * Uses Bamboo's BandanaManager for persistent storage.
 */
@Named
public class DevSecReportStorage {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportStorage.class);
    private static final String BANDANA_KEY_PREFIX = "devsec.report.";

    private final BandanaManager bandanaManager;
    private final Gson gson;

    @Inject
    public DevSecReportStorage(@ComponentImport BandanaManager bandanaManager) {
        this.bandanaManager = bandanaManager;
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
            PlanResultKey planResultKey = buildContext.getPlanResultKey();
            String bandanaKey = BANDANA_KEY_PREFIX + planResultKey.getKey();
            String reportJson = gson.toJson(report);

            log.info("Storing DevSec report for build: {} (JSON size: {} bytes)",
                    planResultKey, reportJson.length());

            // Use global context for simplicity - data is keyed by build result key
            bandanaManager.setValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey, reportJson);

            log.info("Successfully stored DevSec report to Bandana for build: {}", planResultKey);

            // Verify storage
            String stored = (String) bandanaManager.getValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey);
            if (stored != null) {
                log.info("Verified: Report is in Bandana storage (size: {} bytes)", stored.length());
            } else {
                log.error("Verification failed: Report NOT found in Bandana after storing");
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
            PlanResultKey planResultKey = resultsSummary.getPlanResultKey();
            String bandanaKey = BANDANA_KEY_PREFIX + planResultKey.getKey();

            log.debug("Retrieving DevSec report for: {}", planResultKey);

            String reportJson = (String) bandanaManager.getValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey);
            if (reportJson == null || reportJson.isEmpty()) {
                log.debug("No DevSec report found in Bandana for: {}", planResultKey);
                return null;
            }

            log.debug("Found DevSec report for: {} (size: {} bytes)", planResultKey, reportJson.length());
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
            PlanResultKey planResultKey = resultsSummary.getPlanResultKey();
            String bandanaKey = BANDANA_KEY_PREFIX + planResultKey.getKey();

            String reportJson = (String) bandanaManager.getValue(PlanAwareBandanaContext.GLOBAL_CONTEXT, bandanaKey);
            boolean hasReport = reportJson != null && !reportJson.isEmpty();
            log.info("hasReport check for {} (key: {}): {}", planResultKey, bandanaKey, hasReport);
            return hasReport;
        } catch (Exception e) {
            log.error("Failed to check for DevSec report for: {}", resultsSummary.getPlanResultKey(), e);
            return false;
        }
    }
}
