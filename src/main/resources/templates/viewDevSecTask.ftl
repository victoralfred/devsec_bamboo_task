[#-- @ftlvariable name="" type="java.util.Map" --]

<div class="devsec-task-summary">
    <h4>DevSec Security Scan Configuration</h4>

    <table class="aui">
        <tbody>
            <tr>
                <th>Scanners</th>
                <td>
                    [#if gitleaksEnabled]<span class="aui-lozenge aui-lozenge-success">Gitleaks</span>[/#if]
                    [#if semgrepEnabled]<span class="aui-lozenge aui-lozenge-success">Semgrep</span>[/#if]
                    [#if trivyEnabled]<span class="aui-lozenge aui-lozenge-success">Trivy</span>[/#if]
                    [#if osvEnabled]<span class="aui-lozenge aui-lozenge-success">OSV</span>[/#if]
                    [#if !gitleaksEnabled && !semgrepEnabled && !trivyEnabled && !osvEnabled]
                        <span class="aui-lozenge aui-lozenge-error">None selected</span>
                    [/#if]
                </td>
            </tr>

            [#if policyEnabled]
            <tr>
                <th>Policy</th>
                <td>Fail on <strong>${failOnSeverity}</strong> or higher severity</td>
            </tr>
            [/#if]

            [#if complianceEnabled]
            <tr>
                <th>Compliance</th>
                <td>
                    [#if complianceFrameworks?? && complianceFrameworks?size > 0]
                        [#list complianceFrameworks as framework]
                            <span class="aui-lozenge">${framework?upper_case}</span>
                        [/#list]
                    [#else]
                        <em>No frameworks selected</em>
                    [/#if]
                </td>
            </tr>
            [/#if]

            [#if reportEnabled]
            <tr>
                <th>Report</th>
                <td>${reportFormat} &rarr; <code>${reportOutput}</code></td>
            </tr>
            [/#if]

            <tr>
                <th>Timeout</th>
                <td>${pipelineTimeout}</td>
            </tr>

            <tr>
                <th>Fail Fast</th>
                <td>[#if failFast]Yes[#else]No[/#if]</td>
            </tr>

            <tr>
                <th>DevSec Version</th>
                <td>${devsecVersion}</td>
            </tr>

            [#if binaryPath?? && binaryPath?has_content]
            <tr>
                <th>Custom Binary</th>
                <td><code>${binaryPath}</code></td>
            </tr>
            [/#if]
        </tbody>
    </table>
</div>
