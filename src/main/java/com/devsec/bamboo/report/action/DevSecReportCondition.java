package com.devsec.bamboo.report.action;

import com.atlassian.sal.api.component.ComponentLocator;
import com.atlassian.bamboo.plan.PlanKeys;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.plugin.PluginParseException;
import com.atlassian.plugin.web.Condition;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Condition that determines whether to show the Security tab/panel.
 * Returns true only if a DevSec security report exists for the build.
 */
public class DevSecReportCondition implements Condition {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportCondition.class);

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
    public boolean shouldDisplay(Map<String, Object> context) {
        try {
            log.debug("DevSecReportCondition.shouldDisplay called");
            log.debug("Context keys: {}", context.keySet());

            ResultsSummary resultsSummary = getResultsSummaryFromContext(context);

            if (resultsSummary != null) {
                log.debug("ResultsSummary key: {}", resultsSummary.getPlanResultKey());
                DevSecReportStorageService storage = getReportStorage();
                if (storage != null) {
                    boolean hasReport = storage.hasReport(resultsSummary);
                    log.debug("hasReport result: {}", hasReport);
                    return hasReport;
                } else {
                    log.warn("ReportStorage service not available");
                }
            } else {
                log.debug("No ResultsSummary found in context");
            }

            return false;

        } catch (Exception e) {
            log.error("Error checking for DevSec report condition", e);
            return false;
        }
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
