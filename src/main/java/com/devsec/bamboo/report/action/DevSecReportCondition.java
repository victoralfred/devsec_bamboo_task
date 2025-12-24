package com.devsec.bamboo.report.action;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.plugin.PluginParseException;
import com.atlassian.plugin.web.Condition;
import com.devsec.bamboo.report.storage.DevSecReportStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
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
            // Try to get ResultsSummary directly from context
            ResultsSummary resultsSummary = (ResultsSummary) context.get("resultsSummary");

            if (resultsSummary != null) {
                return reportStorage.hasReport(resultsSummary);
            }

            return false;

        } catch (Exception e) {
            log.debug("Error checking for DevSec report condition", e);
            return false;
        }
    }
}
