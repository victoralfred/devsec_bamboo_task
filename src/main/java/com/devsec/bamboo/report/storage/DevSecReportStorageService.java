package com.devsec.bamboo.report.storage;

import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.v2.build.BuildContext;
import com.devsec.bamboo.report.model.DevSecReport;
import org.jetbrains.annotations.Nullable;

/**
 * Service interface for DevSec security report storage.
 * Required for ComponentLocator to work with the storage service.
 */
public interface DevSecReportStorageService {

    /**
     * Stores a security report for a build context.
     * Stores under both job-level and chain-level keys for accessibility.
     */
    void storeReport(BuildContext buildContext, DevSecReport report);

    /**
     * Retrieves a security report for a results summary.
     */
    @Nullable
    DevSecReport getReport(ResultsSummary resultsSummary);

    /**
     * Checks if a security report exists for a results summary.
     */
    boolean hasReport(ResultsSummary resultsSummary);
}
