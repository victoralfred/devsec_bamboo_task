[#-- @ftlvariable name="" type="java.util.Map" --]

[#-- Security Scanners Section --]
<div class="devsec-section">
    <h3>Security Scanners</h3>
    <div class="description">Select which security scanners to run in this pipeline.</div>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.scanner.gitleaks' name='gitleaksEnabled' /]
        <div class="description">Detect secrets and credentials in code using Gitleaks</div>
    </div>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.scanner.semgrep' name='semgrepEnabled' /]
        <div class="description">Static Application Security Testing (SAST) using Semgrep</div>
    </div>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.scanner.trivy' name='trivyEnabled' /]
        <div class="description">Container and dependency vulnerability scanning using Trivy</div>
    </div>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.scanner.osv' name='osvEnabled' /]
        <div class="description">Open Source Vulnerability database scanning using OSV</div>
    </div>
</div>

[#-- Policy Configuration --]
<div class="devsec-section">
    <h3>Policy Evaluation</h3>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.policy.enabled' name='policyEnabled' toggle='true' /]
        <div class="description">Evaluate security policy against scan findings</div>
    </div>

    [@ui.bambooSection dependsOn='policyEnabled' showOn='true']
        <div class="field-group">
            [@ww.select labelKey='devsec.policy.failon' name='failOnSeverity'
                list='severityOptions' listKey='value' listValue='label' /]
            <div class="description">Build will fail if findings meet or exceed this severity</div>
        </div>
    [/@ui.bambooSection]
</div>

[#-- Compliance Mapping --]
<div class="devsec-section">
    <h3>Compliance Mapping</h3>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.compliance.enabled' name='complianceEnabled' toggle='true' /]
        <div class="description">Map findings to compliance framework controls</div>
    </div>

    [@ui.bambooSection dependsOn='complianceEnabled' showOn='true']
        <div class="field-group">
            [@ww.checkboxlist labelKey='devsec.compliance.frameworks' name='complianceFrameworks'
                list='frameworkOptions' listKey='value' listValue='label' /]
            <div class="description">Select compliance frameworks to map against</div>
        </div>
    [/@ui.bambooSection]
</div>

[#-- Report Configuration --]
<div class="devsec-section">
    <h3>Report Generation</h3>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.report.enabled' name='reportEnabled' toggle='true' /]
        <div class="description">Generate a security report after scanning</div>
    </div>

    [@ui.bambooSection dependsOn='reportEnabled' showOn='true']
        <div class="field-group">
            [@ww.select labelKey='devsec.report.format' name='reportFormat'
                list='formatOptions' listKey='value' listValue='label' /]
            <div class="description">Output format for the security report</div>
        </div>

        <div class="field-group">
            [@ww.textfield labelKey='devsec.report.output' name='reportOutput' cssClass='long-field' /]
            <div class="description">Output file path relative to working directory</div>
        </div>
    [/@ui.bambooSection]
</div>

[#-- Execution Settings --]
<div class="devsec-section">
    <h3>Execution Settings</h3>

    <div class="field-group">
        [@ww.textfield labelKey='devsec.timeout' name='pipelineTimeout' cssClass='short-field' /]
        <div class="description">Pipeline timeout (e.g., 30m, 1h, 10m30s)</div>
    </div>

    <div class="field-group">
        [@ww.checkbox labelKey='devsec.failfast' name='failFast' toggle='true' /]
        <div class="description">Stop execution on first stage failure</div>
    </div>

    [@ui.bambooSection dependsOn='failFast' showOn='true']
        <div class="aui-message aui-message-warning">
            <p class="title"><strong>Warning</strong></p>
            <p>When enabled, if any stage fails (e.g., policy check finds high severity issues),
            the pipeline will stop immediately. This means the report stage may not run and
            security findings will only be visible in the build log, not in the Security tab.</p>
        </div>
    [/@ui.bambooSection]
</div>

[#-- Binary Configuration --]
<div class="devsec-section">
    <h3>DevSec Binary</h3>

    <div class="field-group">
        [@ww.textfield labelKey='devsec.version' name='devsecVersion' cssClass='medium-field' /]
        <div class="description">Version to use (e.g., v0.1.1) or 'latest' for newest release</div>
    </div>

    <div class="field-group">
        [@ww.textfield labelKey='devsec.binarypath' name='binaryPath' cssClass='long-field' /]
        <div class="description">Custom binary path (leave empty for auto-download from GitHub)</div>
    </div>
</div>
