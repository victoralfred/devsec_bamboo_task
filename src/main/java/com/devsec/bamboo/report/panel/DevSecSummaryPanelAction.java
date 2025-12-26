package com.devsec.bamboo.report.panel;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.plugin.PluginParseException;
import com.atlassian.plugin.web.ContextProvider;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.storage.DevSecReportStorage;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * Context provider for the DevSec security summary web panel.
 * Provides context data to the FreeMarker template.
 */
@Named
public class DevSecSummaryPanelAction implements ContextProvider {

    private final DevSecReportStorage reportStorage;

    @Inject
    public DevSecSummaryPanelAction(DevSecReportStorage reportStorage) {
        this.reportStorage = reportStorage;
    }

    @Override
    public void init(Map<String, String> params) throws PluginParseException {
        // No initialization needed
    }

    @Override
    public Map<String, Object> getContextMap(Map<String, Object> context) {
        Map<String, Object> result = new HashMap<>(context);

        // Get context path from request
        String contextPath = "";
        Object reqObj = context.get("req");
        if (reqObj instanceof HttpServletRequest) {
            contextPath = ((HttpServletRequest) reqObj).getContextPath();
        }

        // Try different context keys - Bamboo uses different keys in different contexts
        ResultsSummary resultsSummary = null;
        if (context.get("resultsSummary") != null) {
            resultsSummary = (ResultsSummary) context.get("resultsSummary");
        } else if (context.get("resultSummary") != null) {
            resultsSummary = (ResultsSummary) context.get("resultSummary");
        }

        if (resultsSummary != null) {
            DevSecReport report = reportStorage.getReport(resultsSummary);
            if (report != null) {
                // Use unique summary to avoid counting duplicates
                result.put("summary", report.getUniqueSummary());
                result.put("hasSecurityReport", true);
                result.put("securityTabUrl", contextPath + "/plugins/servlet/devsec/security?buildKey=" + resultsSummary.getPlanResultKey().getKey());
                result.put("scannerCount", report.getScannersRun().size());
                result.put("uniqueCount", report.getUniqueFindingsCount());
            } else {
                result.put("hasSecurityReport", false);
            }
        } else {
            result.put("hasSecurityReport", false);
        }

        return result;
    }
}
