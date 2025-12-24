package com.devsec.bamboo.report.action;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.model.SeveritySummary;
import com.devsec.bamboo.report.storage.DevSecReportStorage;
import com.opensymphony.xwork2.ActionSupport;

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

    private final DevSecReportStorage reportStorage;

    private ResultsSummary resultsSummary;
    private DevSecReport securityReport;
    private String filterSeverity;
    private String filterScanner;

    @Inject
    public ViewSecurityReportAction(DevSecReportStorage reportStorage) {
        this.reportStorage = reportStorage;
    }

    @Override
    public String execute() {
        if (resultsSummary == null) {
            return ERROR;
        }

        securityReport = reportStorage.getReport(resultsSummary);
        if (securityReport == null) {
            return "noReport";
        }

        return SUCCESS;
    }

    public void setResultsSummary(ResultsSummary resultsSummary) {
        this.resultsSummary = resultsSummary;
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
