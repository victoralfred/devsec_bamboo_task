package com.devsec.bamboo.report.action;

import com.atlassian.bamboo.plan.PlanKeys;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.plugin.spring.scanner.annotation.imports.ComponentImport;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.model.SeveritySummary;
import com.devsec.bamboo.report.storage.DevSecReportStorage;
import com.opensymphony.xwork2.ActionSupport;
import org.apache.struts2.ServletActionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * XWork action for the Security Report tab.
 * Displays detailed security findings for a build result.
 */
@Named
public class ViewSecurityReportAction extends ActionSupport {

    private static final Logger log = LoggerFactory.getLogger(ViewSecurityReportAction.class);

    private final DevSecReportStorage reportStorage;
    private final ResultsSummaryManager resultsSummaryManager;

    private ResultsSummary resultsSummary;
    private DevSecReport securityReport;
    private String filterSeverity;
    private String filterScanner;
    private String buildKey;

    @Inject
    public ViewSecurityReportAction(DevSecReportStorage reportStorage,
                                     @ComponentImport ResultsSummaryManager resultsSummaryManager) {
        this.reportStorage = reportStorage;
        this.resultsSummaryManager = resultsSummaryManager;
    }

    @Override
    public String execute() {
        // Extract build key from URL path
        String requestUri = ServletActionContext.getRequest().getRequestURI();
        String buildResultKey = extractBuildKeyFromUri(requestUri);

        if (buildResultKey == null || buildResultKey.isEmpty()) {
            log.warn("Could not extract build key from URI: {}", requestUri);
            return ERROR;
        }

        log.debug("Loading security report for build: {}", buildResultKey);

        try {
            PlanResultKey planResultKey = PlanKeys.getPlanResultKey(buildResultKey);
            resultsSummary = resultsSummaryManager.getResultsSummary(planResultKey);
        } catch (Exception e) {
            log.error("Failed to load results summary for key: {}", buildResultKey, e);
            return ERROR;
        }

        if (resultsSummary == null) {
            log.warn("No results summary found for key: {}", buildResultKey);
            return ERROR;
        }

        securityReport = reportStorage.getReport(resultsSummary);
        if (securityReport == null) {
            return "noReport";
        }

        return SUCCESS;
    }

    /**
     * Extracts the build result key from the request URI.
     * URI format: /browse/PROJ-PLAN-123/security
     */
    private String extractBuildKeyFromUri(String uri) {
        if (uri == null) {
            return null;
        }

        // Remove context path prefix if present
        if (uri.contains("/browse/")) {
            int browseIndex = uri.indexOf("/browse/") + 8;
            String remainder = uri.substring(browseIndex);

            // Remove /security suffix
            if (remainder.endsWith("/security")) {
                return remainder.substring(0, remainder.length() - 9);
            }
        }

        return null;
    }

    public void setBuildKey(String buildKey) {
        this.buildKey = buildKey;
    }

    public String getBuildKey() {
        return buildKey;
    }

    public ResultsSummary getResultsSummary() {
        return resultsSummary;
    }

    public DevSecReport getSecurityReport() {
        return securityReport;
    }

    public SeveritySummary getSummary() {
        return securityReport != null ? securityReport.getSummary() : null;
    }

    /**
     * Returns findings filtered by the current filter settings.
     */
    public List<DevSecFinding> getFilteredFindings() {
        if (securityReport == null) {
            return Collections.emptyList();
        }

        List<DevSecFinding> findings = securityReport.getFindingsSortedBySeverity();

        // Apply severity filter
        if (filterSeverity != null && !filterSeverity.isEmpty()) {
            findings = findings.stream()
                    .filter(f -> filterSeverity.equalsIgnoreCase(f.getSeverity()))
                    .collect(Collectors.toList());
        }

        // Apply scanner filter
        if (filterScanner != null && !filterScanner.isEmpty()) {
            findings = findings.stream()
                    .filter(f -> filterScanner.equalsIgnoreCase(f.getScanner()))
                    .collect(Collectors.toList());
        }

        return findings;
    }

    /**
     * Returns list of scanners that ran.
     */
    public List<String> getScannersRun() {
        return securityReport != null ? securityReport.getScannersRunList() : Collections.emptyList();
    }

    /**
     * Checks if there are any findings.
     */
    public boolean hasFindings() {
        return securityReport != null && securityReport.hasFindings();
    }

    // Filter getters and setters
    public String getFilterSeverity() {
        return filterSeverity;
    }

    public void setFilterSeverity(String filterSeverity) {
        this.filterSeverity = filterSeverity;
    }

    public String getFilterScanner() {
        return filterScanner;
    }

    public void setFilterScanner(String filterScanner) {
        this.filterScanner = filterScanner;
    }
}
