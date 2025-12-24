[#-- @ftlvariable name="action" type="com.devsec.bamboo.report.action.ViewSecurityReportAction" --]
[#-- @ftlvariable name="resultsSummary" type="com.atlassian.bamboo.resultsummary.ResultsSummary" --]

<html>
<head>
    <title>Security Report - ${resultsSummary.planResultKey}</title>
    <meta name="tab" content="devsec-security-tab"/>
</head>
<body>

<div class="devsec-no-report">
    <h2>Security Scan Report</h2>

    <div class="aui-message aui-message-info">
        <p class="title">
            <strong>No Security Report Available</strong>
        </p>
        <p>No DevSec security scan report was found for this build result.</p>
        <p>This could happen if:</p>
        <ul>
            <li>The DevSec security scan task was not configured for this job</li>
            <li>Report generation was disabled in the task configuration</li>
            <li>The scan encountered an error before generating the report</li>
            <li>The build was run before the DevSec plugin was installed</li>
        </ul>
        <p>
            Check the build logs for more information about the DevSec scan execution.
        </p>
    </div>
</div>

<style>
.devsec-no-report {
    padding: 20px;
}
.devsec-no-report ul {
    margin-top: 10px;
}
</style>

</body>
</html>
