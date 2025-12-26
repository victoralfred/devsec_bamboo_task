package com.devsec.bamboo.jira.model;

import java.io.Serializable;

/**
 * Represents cached Jira status information for display in the UI.
 */
public class JiraCachedStatus implements Serializable {

    private static final long serialVersionUID = 1L;

    private String issueKey;
    private String status;
    private String statusCategory;
    private String issueUrl;

    public JiraCachedStatus() {
    }

    public JiraCachedStatus(String issueKey, String status, String statusCategory, String issueUrl) {
        this.issueKey = issueKey;
        this.status = status;
        this.statusCategory = statusCategory;
        this.issueUrl = issueUrl;
    }

    public String getIssueKey() {
        return issueKey;
    }

    public void setIssueKey(String issueKey) {
        this.issueKey = issueKey;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStatusCategory() {
        return statusCategory;
    }

    public void setStatusCategory(String statusCategory) {
        this.statusCategory = statusCategory;
    }

    public String getIssueUrl() {
        return issueUrl;
    }

    public void setIssueUrl(String issueUrl) {
        this.issueUrl = issueUrl;
    }

    /**
     * Returns the CSS class for the status badge based on status category.
     */
    public String getStatusBadgeClass() {
        if (statusCategory == null) {
            return "aui-lozenge";
        }
        switch (statusCategory.toLowerCase()) {
            case "done":
                return "aui-lozenge aui-lozenge-success";
            case "indeterminate":
                return "aui-lozenge aui-lozenge-current";
            case "new":
            default:
                return "aui-lozenge";
        }
    }

    /**
     * Returns true if the issue is in a resolved/done state.
     */
    public boolean isResolved() {
        return "done".equalsIgnoreCase(statusCategory);
    }

    @Override
    public String toString() {
        return "JiraCachedStatus{" +
                "issueKey='" + issueKey + '\'' +
                ", status='" + status + '\'' +
                ", statusCategory='" + statusCategory + '\'' +
                '}';
    }
}
