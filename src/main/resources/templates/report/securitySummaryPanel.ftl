[#-- @ftlvariable name="action" type="com.devsec.bamboo.report.panel.DevSecSummaryPanelAction" --]

[#if action.hasSecurityReport()]
<div class="devsec-summary-panel">
    <h3 class="devsec-panel-title">
        <span class="aui-icon aui-icon-small aui-iconfont-warning"></span>
        Security Scan Results
    </h3>

    [#assign summary = action.summary!]
    [#if summary??]
        <div class="devsec-severity-counts">
            [#if summary.critical > 0]
                <span class="aui-lozenge aui-lozenge-error devsec-lozenge">${summary.critical} Critical</span>
            [/#if]
            [#if summary.high > 0]
                <span class="aui-lozenge aui-lozenge-moved devsec-lozenge">${summary.high} High</span>
            [/#if]
            [#if summary.medium > 0]
                <span class="aui-lozenge aui-lozenge-current devsec-lozenge">${summary.medium} Medium</span>
            [/#if]
            [#if summary.low > 0]
                <span class="aui-lozenge aui-lozenge-subtle devsec-lozenge">${summary.low} Low</span>
            [/#if]
            [#if summary.info > 0]
                <span class="aui-lozenge devsec-lozenge">${summary.info} Info</span>
            [/#if]
            [#if summary.total == 0]
                <span class="aui-lozenge aui-lozenge-success devsec-lozenge">No Findings</span>
            [/#if]
        </div>

        <p class="devsec-panel-footer">
            <span class="devsec-total">${summary.total} total findings</span>
            <a href="${action.securityTabUrl}" class="aui-button aui-button-link devsec-view-details">
                View Details &rarr;
            </a>
        </p>
    [/#if]
</div>

<style>
.devsec-summary-panel {
    padding: 12px;
    background: #f4f5f7;
    border-radius: 3px;
    margin-bottom: 15px;
}
.devsec-panel-title {
    margin: 0 0 10px 0;
    font-size: 14px;
    font-weight: 600;
}
.devsec-severity-counts {
    display: flex;
    flex-wrap: wrap;
    gap: 5px;
    margin-bottom: 10px;
}
.devsec-lozenge {
    font-size: 11px;
}
.devsec-panel-footer {
    margin: 0;
    display: flex;
    justify-content: space-between;
    align-items: center;
}
.devsec-total {
    color: #6b778c;
    font-size: 12px;
}
.devsec-view-details {
    font-size: 12px;
}
</style>
[/#if]
