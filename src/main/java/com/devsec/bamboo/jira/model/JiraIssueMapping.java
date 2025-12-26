package com.devsec.bamboo.jira.model;

import java.io.Serializable;
import java.util.Date;

/**
 * Represents a mapping between a security finding (by content hash) and a Jira issue.
 * Persists across builds to maintain issue tracking consistency.
 */
public class JiraIssueMapping implements Serializable {

    private static final long serialVersionUID = 1L;

    private String contentHash;
    private String jiraIssueKey;
    private String jiraProjectKey;
    private String issueType;
    private String jiraStatus;
    private String jiraStatusCategory;
    private Date createdAt;
    private Date lastStatusSync;
    private String lastSeenInBuildKey;

    public JiraIssueMapping() {
    }

    private JiraIssueMapping(Builder builder) {
        this.contentHash = builder.contentHash;
        this.jiraIssueKey = builder.jiraIssueKey;
        this.jiraProjectKey = builder.jiraProjectKey;
        this.issueType = builder.issueType;
        this.jiraStatus = builder.jiraStatus;
        this.jiraStatusCategory = builder.jiraStatusCategory;
        this.createdAt = builder.createdAt;
        this.lastStatusSync = builder.lastStatusSync;
        this.lastSeenInBuildKey = builder.lastSeenInBuildKey;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public String getJiraIssueKey() {
        return jiraIssueKey;
    }

    public void setJiraIssueKey(String jiraIssueKey) {
        this.jiraIssueKey = jiraIssueKey;
    }

    public String getJiraProjectKey() {
        return jiraProjectKey;
    }

    public void setJiraProjectKey(String jiraProjectKey) {
        this.jiraProjectKey = jiraProjectKey;
    }

    public String getIssueType() {
        return issueType;
    }

    public void setIssueType(String issueType) {
        this.issueType = issueType;
    }

    public String getJiraStatus() {
        return jiraStatus;
    }

    public void setJiraStatus(String jiraStatus) {
        this.jiraStatus = jiraStatus;
    }

    public String getJiraStatusCategory() {
        return jiraStatusCategory;
    }

    public void setJiraStatusCategory(String jiraStatusCategory) {
        this.jiraStatusCategory = jiraStatusCategory;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Date getLastStatusSync() {
        return lastStatusSync;
    }

    public void setLastStatusSync(Date lastStatusSync) {
        this.lastStatusSync = lastStatusSync;
    }

    public String getLastSeenInBuildKey() {
        return lastSeenInBuildKey;
    }

    public void setLastSeenInBuildKey(String lastSeenInBuildKey) {
        this.lastSeenInBuildKey = lastSeenInBuildKey;
    }

    /**
     * Returns true if the Jira issue is in a resolved/done state.
     */
    public boolean isResolved() {
        return "done".equalsIgnoreCase(jiraStatusCategory);
    }

    /**
     * Returns true if status needs refresh (older than given interval).
     */
    public boolean needsStatusSync(long syncIntervalMs) {
        if (lastStatusSync == null) {
            return true;
        }
        long elapsed = System.currentTimeMillis() - lastStatusSync.getTime();
        return elapsed > syncIntervalMs;
    }

    @Override
    public String toString() {
        return "JiraIssueMapping{" +
                "contentHash='" + contentHash + '\'' +
                ", jiraIssueKey='" + jiraIssueKey + '\'' +
                ", jiraStatus='" + jiraStatus + '\'' +
                ", jiraStatusCategory='" + jiraStatusCategory + '\'' +
                '}';
    }

    public static class Builder {
        private String contentHash;
        private String jiraIssueKey;
        private String jiraProjectKey;
        private String issueType;
        private String jiraStatus;
        private String jiraStatusCategory;
        private Date createdAt;
        private Date lastStatusSync;
        private String lastSeenInBuildKey;

        public Builder contentHash(String contentHash) {
            this.contentHash = contentHash;
            return this;
        }

        public Builder jiraIssueKey(String jiraIssueKey) {
            this.jiraIssueKey = jiraIssueKey;
            return this;
        }

        public Builder jiraProjectKey(String jiraProjectKey) {
            this.jiraProjectKey = jiraProjectKey;
            return this;
        }

        public Builder issueType(String issueType) {
            this.issueType = issueType;
            return this;
        }

        public Builder jiraStatus(String jiraStatus) {
            this.jiraStatus = jiraStatus;
            return this;
        }

        public Builder jiraStatusCategory(String jiraStatusCategory) {
            this.jiraStatusCategory = jiraStatusCategory;
            return this;
        }

        public Builder createdAt(Date createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder lastStatusSync(Date lastStatusSync) {
            this.lastStatusSync = lastStatusSync;
            return this;
        }

        public Builder lastSeenInBuildKey(String lastSeenInBuildKey) {
            this.lastSeenInBuildKey = lastSeenInBuildKey;
            return this;
        }

        public JiraIssueMapping build() {
            return new JiraIssueMapping(this);
        }
    }
}
