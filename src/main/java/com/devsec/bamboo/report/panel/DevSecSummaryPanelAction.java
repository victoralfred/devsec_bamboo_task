package com.devsec.bamboo.report.panel;

import com.atlassian.sal.api.component.ComponentLocator;
import com.atlassian.bamboo.plan.PlanKeys;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.plugin.PluginParseException;
import com.atlassian.plugin.web.ContextProvider;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.model.SeveritySummary;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * Context provider for the DevSec security summary web panel.
 * Provides context data to the FreeMarker template.
 */
public class DevSecSummaryPanelAction implements ContextProvider {

    private static final Logger log = LoggerFactory.getLogger(DevSecSummaryPanelAction.class);

    private volatile DevSecReportStorageService reportStorage;
    private volatile ResultsSummaryManager resultsSummaryManager;

    private DevSecReportStorageService getReportStorage() {
        if (reportStorage == null) {
            synchronized (this) {
                if (reportStorage == null) {
                    reportStorage = ComponentLocator.getComponent(DevSecReportStorageService.class);
                }
            }
        }
        return reportStorage;
    }

    private ResultsSummaryManager getResultsSummaryManager() {
        if (resultsSummaryManager == null) {
            synchronized (this) {
                if (resultsSummaryManager == null) {
                    resultsSummaryManager = ComponentLocator.getComponent(ResultsSummaryManager.class);
                }
            }
        }
        return resultsSummaryManager;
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

        ResultsSummary resultsSummary = getResultsSummaryFromContext(context);

        if (resultsSummary != null) {
            DevSecReportStorageService storage = getReportStorage();
            if (storage != null) {
                DevSecReport report = storage.getReport(resultsSummary);
                if (report != null) {
                    // Use unique summary to avoid counting duplicates
                    // Pass summary as a Map to avoid FreeMarker bean exposure issues
                    SeveritySummary summaryObj = report.getUniqueSummary();
                    Map<String, Object> summary = new HashMap<>();
                    summary.put("critical", summaryObj.getCritical());
                    summary.put("high", summaryObj.getHigh());
                    summary.put("medium", summaryObj.getMedium());
                    summary.put("low", summaryObj.getLow());
                    summary.put("info", summaryObj.getInfo());
                    summary.put("total", summaryObj.getTotal());
                    result.put("summary", summary);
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
        } else {
            result.put("hasSecurityReport", false);
        }

        return result;
    }

    /**
     * Attempts to get ResultsSummary from various context keys or by looking up via buildKey.
     */
    private ResultsSummary getResultsSummaryFromContext(Map<String, Object> context) {
        // Try "resultsSummary" (plural - used in some contexts)
        if (context.get("resultsSummary") != null) {
            log.debug("Found resultsSummary (plural) in context");
            return (ResultsSummary) context.get("resultsSummary");
        }

        // Try "resultSummary" (singular - used in job/chain result views)
        if (context.get("resultSummary") != null) {
            log.debug("Found resultSummary (singular) in context");
            return (ResultsSummary) context.get("resultSummary");
        }

        // Try to look up via buildKey
        Object buildKeyObj = context.get("buildKey");
        if (buildKeyObj != null) {
            String buildKey = buildKeyObj.toString();
            log.debug("Attempting to look up ResultsSummary via buildKey: {}", buildKey);
            try {
                ResultsSummaryManager manager = getResultsSummaryManager();
                if (manager != null) {
                    PlanResultKey planResultKey = PlanKeys.getPlanResultKey(buildKey);
                    ResultsSummary summary = manager.getResultsSummary(planResultKey);
                    if (summary != null) {
                        log.debug("Found ResultsSummary via buildKey lookup");
                        return summary;
                    }
                }
            } catch (Exception e) {
                log.debug("Failed to look up ResultsSummary via buildKey: {}", e.getMessage());
            }
        }

        return null;
    }
}
