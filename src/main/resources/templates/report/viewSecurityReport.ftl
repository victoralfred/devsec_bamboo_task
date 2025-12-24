[#-- @ftlvariable name="action" type="com.devsec.bamboo.report.action.ViewSecurityReportAction" --]
[#-- @ftlvariable name="resultsSummary" type="com.atlassian.bamboo.resultsummary.ResultsSummary" --]

<html>
<head>
    <title>Security Report - ${resultsSummary.planResultKey}</title>
    <meta name="tab" content="devsec-security-tab"/>
</head>
<body>

<div class="devsec-security-report">
    <h2>Security Scan Report</h2>

    [#assign report = action.securityReport!]
    [#assign summary = action.summary!]

    [#if report??]
        <!-- Summary Section -->
        <div class="aui-group devsec-report-summary">
            <div class="aui-item">
                <h3>Findings Summary</h3>
                <table class="aui devsec-severity-table">
                    <thead>
                        <tr>
                            <th>Severity</th>
                            <th>Count</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr class="severity-critical">
                            <td><span class="aui-lozenge aui-lozenge-error">Critical</span></td>
                            <td>${summary.critical!0}</td>
                        </tr>
                        <tr class="severity-high">
                            <td><span class="aui-lozenge aui-lozenge-moved">High</span></td>
                            <td>${summary.high!0}</td>
                        </tr>
                        <tr class="severity-medium">
                            <td><span class="aui-lozenge aui-lozenge-current">Medium</span></td>
                            <td>${summary.medium!0}</td>
                        </tr>
                        <tr class="severity-low">
                            <td><span class="aui-lozenge aui-lozenge-subtle">Low</span></td>
                            <td>${summary.low!0}</td>
                        </tr>
                        <tr class="severity-info">
                            <td><span class="aui-lozenge">Info</span></td>
                            <td>${summary.info!0}</td>
                        </tr>
                        <tr class="total-row">
                            <td><strong>Total</strong></td>
                            <td><strong>${summary.total!0}</strong></td>
                        </tr>
                    </tbody>
                </table>
            </div>

            <div class="aui-item">
                <h3>Scanners</h3>
                <ul class="devsec-scanners-list">
                    [#list action.scannersRun as scanner]
                        <li>
                            <span class="aui-icon aui-icon-small aui-iconfont-approve"></span>
                            ${scanner}
                        </li>
                    [#else]
                        <li>No scanner information available</li>
                    [/#list]
                </ul>
            </div>
        </div>

        <!-- Filters -->
        <div class="devsec-filters">
            <form method="get" class="aui">
                <label for="filterSeverity">Severity:</label>
                <select id="filterSeverity" name="filterSeverity" class="select">
                    <option value="">All</option>
                    <option value="critical" [#if (action.filterSeverity!'') == 'critical']selected[/#if]>Critical</option>
                    <option value="high" [#if (action.filterSeverity!'') == 'high']selected[/#if]>High</option>
                    <option value="medium" [#if (action.filterSeverity!'') == 'medium']selected[/#if]>Medium</option>
                    <option value="low" [#if (action.filterSeverity!'') == 'low']selected[/#if]>Low</option>
                    <option value="info" [#if (action.filterSeverity!'') == 'info']selected[/#if]>Info</option>
                </select>

                <label for="filterScanner">Scanner:</label>
                <select id="filterScanner" name="filterScanner" class="select">
                    <option value="">All</option>
                    [#list action.scannersRun as scanner]
                        <option value="${scanner}" [#if (action.filterScanner!'') == scanner]selected[/#if]>${scanner}</option>
                    [/#list]
                </select>

                <button type="submit" class="aui-button">Filter</button>
            </form>
        </div>

        <!-- Findings Table -->
        <div class="devsec-findings">
            <h3>Findings</h3>

            [#assign findings = action.filteredFindings]
            [#if findings?? && findings?size > 0]
                <table class="aui devsec-findings-table">
                    <thead>
                        <tr>
                            <th style="width: 100px;">Severity</th>
                            <th>Title</th>
                            <th style="width: 100px;">Scanner</th>
                            <th style="width: 200px;">Location</th>
                            <th style="width: 150px;">Rule</th>
                        </tr>
                    </thead>
                    <tbody>
                        [#list findings as finding]
                            <tr class="finding-row severity-${(finding.severity!'info')?lower_case}">
                                <td>
                                    [#switch (finding.severity!'info')?lower_case]
                                        [#case "critical"]
                                            <span class="aui-lozenge aui-lozenge-error">Critical</span>
                                            [#break]
                                        [#case "high"]
                                            <span class="aui-lozenge aui-lozenge-moved">High</span>
                                            [#break]
                                        [#case "medium"]
                                            <span class="aui-lozenge aui-lozenge-current">Medium</span>
                                            [#break]
                                        [#case "low"]
                                            <span class="aui-lozenge aui-lozenge-subtle">Low</span>
                                            [#break]
                                        [#default]
                                            <span class="aui-lozenge">Info</span>
                                    [/#switch]
                                </td>
                                <td>
                                    <strong>${finding.title!finding.ruleId!'Unknown'}</strong>
                                    [#if finding.description??]
                                        <p class="finding-description">${finding.description}</p>
                                    [/#if]
                                </td>
                                <td>${finding.scanner!'Unknown'}</td>
                                <td>
                                    [#if finding.filePath??]
                                        <code class="finding-location">${finding.location}</code>
                                    [#else]
                                        <span class="no-location">-</span>
                                    [/#if]
                                </td>
                                <td>
                                    [#if finding.ruleId??]
                                        <code>${finding.ruleId}</code>
                                    [#else]
                                        -
                                    [/#if]
                                </td>
                            </tr>
                        [/#list]
                    </tbody>
                </table>
            [#else]
                <div class="aui-message aui-message-success">
                    <p class="title">
                        <strong>No security findings detected</strong>
                    </p>
                    <p>The security scan completed without detecting any issues.</p>
                </div>
            [/#if]
        </div>
    [#else]
        <div class="aui-message aui-message-warning">
            <p class="title"><strong>Report Not Available</strong></p>
            <p>The security report data could not be loaded.</p>
        </div>
    [/#if]
</div>

<style>
.devsec-security-report {
    padding: 20px;
}
.devsec-report-summary {
    margin-bottom: 20px;
}
.devsec-severity-table {
    min-width: 200px;
}
.devsec-severity-table .total-row td {
    border-top: 2px solid #dfe1e6;
}
.devsec-scanners-list {
    list-style: none;
    padding: 0;
    margin: 0;
}
.devsec-scanners-list li {
    padding: 5px 0;
}
.devsec-filters {
    margin: 20px 0;
    padding: 15px;
    background: #f4f5f7;
    border-radius: 3px;
}
.devsec-filters label {
    margin-right: 5px;
    font-weight: 600;
}
.devsec-filters select {
    margin-right: 15px;
}
.devsec-findings-table {
    width: 100%;
}
.devsec-findings-table code {
    font-size: 12px;
    background: #f4f5f7;
    padding: 2px 6px;
    border-radius: 3px;
}
.finding-row.severity-critical {
    background-color: rgba(222, 53, 11, 0.05);
}
.finding-row.severity-high {
    background-color: rgba(255, 171, 0, 0.05);
}
.finding-description {
    margin: 5px 0 0 0;
    color: #6b778c;
    font-size: 12px;
}
.finding-location {
    word-break: break-all;
}
.no-location {
    color: #6b778c;
}
</style>

</body>
</html>
