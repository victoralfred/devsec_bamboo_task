package com.devsec.bamboo.report.action;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.plugin.PluginParseException;
import com.atlassian.plugin.web.Condition;
import com.devsec.bamboo.report.storage.DevSecReportStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.Map;

/**
 * Condition that determines whether to show the Security tab/panel.
 * Returns true only if a DevSec security report exists for the build.
 */
@Named
public class DevSecReportCondition implements Condition {

    private static final Logger log = LoggerFactory.getLogger(DevSecReportCondition.class);

    private final DevSecReportStorage reportStorage;

    @Inject
    public DevSecReportCondition(DevSecReportStorage reportStorage) {
        this.reportStorage = reportStorage;
    }

    @Override
    public void init(Map<String, String> params) throws PluginParseException {
        // No initialization needed
    }

    @Override
    public boolean shouldDisplay(Map<String, Object> context) {
        try {
            log.info("DevSecReportCondition.shouldDisplay called");
            log.info("Context keys: {}", context.keySet());

            // Try different context keys - Bamboo uses different keys in different contexts
            ResultsSummary resultsSummary = null;

            // Try "resultsSummary" (plural - used in some contexts)
            if (context.get("resultsSummary") != null) {
                resultsSummary = (ResultsSummary) context.get("resultsSummary");
                log.info("Found resultsSummary (plural) in context");
            }
            // Try "resultSummary" (singular - used in job/chain result views)
            else if (context.get("resultSummary") != null) {
                resultsSummary = (ResultsSummary) context.get("resultSummary");
                log.info("Found resultSummary (singular) in context");
            }

            if (resultsSummary != null) {
                log.info("ResultsSummary key: {}", resultsSummary.getPlanResultKey());
                boolean hasReport = reportStorage.hasReport(resultsSummary);
                log.info("hasReport result: {}", hasReport);
                return hasReport;
            } else {
                log.warn("No ResultsSummary found in context");
            }

            return false;

        } catch (Exception e) {
            log.error("Error checking for DevSec report condition", e);
            return false;
        }
    }
}
