package com.devsec.bamboo.report.processor;

import com.atlassian.bamboo.build.CustomBuildProcessorServer;
import com.atlassian.bamboo.v2.build.BuildContext;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Server-side build processor that runs after the build returns from the agent.
 * Extracts the DevSec security report from CustomBuildData and stores it to Bandana
 * for persistent server-side access.
 */
public class DevSecReportProcessor implements CustomBuildProcessorServer {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportProcessor.class);
    private static final String CUSTOM_DATA_KEY = "devsec.report";
    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .create();

    private BuildContext buildContext;

    @Override
    public void init(@NotNull BuildContext buildContext) {
        this.buildContext = buildContext;
    }

    @NotNull
    @Override
    public BuildContext call() throws Exception {
        log.debug("DevSecReportProcessor running for build: {}", buildContext.getPlanResultKey());

        try {
            // Get custom build data from the build result
            Map<String, String> customData = buildContext.getBuildResult().getCustomBuildData();

            if (customData == null) {
                log.debug("No custom build data available");
                return buildContext;
            }

            String reportJson = customData.get(CUSTOM_DATA_KEY);

            if (reportJson == null || reportJson.isEmpty()) {
                log.debug("No DevSec report found in custom build data");
                return buildContext;
            }

            log.info("Found DevSec report in custom build data for {}, size: {} bytes",
                    buildContext.getPlanResultKey(), reportJson.length());

            // Parse the report to validate it
            DevSecReport report = GSON.fromJson(reportJson, DevSecReport.class);

            if (report == null) {
                log.warn("Failed to parse DevSec report from custom build data");
                return buildContext;
            }

            // Store to Bandana via storage service
            DevSecReportStorageService storage = ComponentLocator.getComponent(DevSecReportStorageService.class);

            if (storage != null) {
                storage.storeReport(buildContext, report);
                log.info("DevSec report stored to Bandana for build: {} ({} findings)",
                        buildContext.getPlanResultKey(), report.getFindings().size());
            } else {
                log.warn("DevSecReportStorageService not available, report not stored to Bandana");
            }

        } catch (Exception e) {
            log.error("Error processing DevSec report for build: {}", buildContext.getPlanResultKey(), e);
        }

        return buildContext;
    }
}
