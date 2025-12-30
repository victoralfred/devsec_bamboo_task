# DevSec Bamboo Plugin

A native Atlassian Bamboo plugin that integrates [DevSec](https://github.com/victoralfred/devsec) security scanning into your CI/CD pipelines.

## Features

- **Security Scanners**
  - Gitleaks - Secret detection in code and git history
  - Semgrep - Static Application Security Testing (SAST)
  - Trivy - Container and dependency vulnerability scanning
  - OSV - Open Source Vulnerability database scanning

- **Policy Evaluation**
  - Configurable severity thresholds (Critical, High, Medium, Low)
  - OPA/Rego policy support for custom rules
  - Fail builds based on severity levels

- **Compliance Mapping**
  - SOC2 compliance framework
  - ISO27001 security controls
  - GDPR data protection requirements

- **Security Report Tab**
  - Integrated findings view in build results
  - Severity-based filtering and sorting
  - Content-based deduplication of findings

- **Jira Integration**
  - Create Jira issues directly from security findings
  - Automatic status synchronization
  - Track remediation progress across builds

- **Remote Agent Support**
  - Full compatibility with Bamboo remote agents
  - Automatic report synchronization to server

## Requirements

### Bamboo Server
- Bamboo 12.x Data Center
- Java 21 or higher

### DevSec Binary
The plugin requires the DevSec CLI binary to execute security scans. You can either:
1. Let the plugin auto-download the binary (requires internet access)
2. Pre-install the binary for offline/air-gapped environments

## Installation

### Online Installation

1. Download the latest release:
   ```
   https://github.com/victoralfred/devsec_bamboo_task/releases/download/v1.0.0/devsec-bamboo-plugin-1.0.0.jar
   ```

2. Go to Bamboo **Administration > Manage apps**

3. Click **Upload app** and select the JAR file

4. The plugin will be enabled automatically

### Offline / Air-Gapped Installation

For environments without internet access, you need to pre-install both the plugin and the DevSec binary.

#### Step 1: Download Required Files

On a machine with internet access, download:

1. **Plugin JAR**:
   ```bash
   curl -LO https://github.com/victoralfred/devsec_bamboo_task/releases/download/v1.0.0/devsec-bamboo-plugin-1.0.0.jar
   ```

2. **DevSec Binary** (choose your platform):
   ```bash
   # Linux AMD64
   curl -LO https://github.com/victoralfred/devsec/releases/download/v0.1.1/devsec_Linux_x86_64.tar.gz

   # Linux ARM64
   curl -LO https://github.com/victoralfred/devsec/releases/download/v0.1.1/devsec_Linux_arm64.tar.gz

   # macOS AMD64
   curl -LO https://github.com/victoralfred/devsec/releases/download/v0.1.1/devsec_Darwin_x86_64.tar.gz

   # macOS ARM64 (Apple Silicon)
   curl -LO https://github.com/victoralfred/devsec/releases/download/v0.1.1/devsec_Darwin_arm64.tar.gz

   # Windows AMD64
   curl -LO https://github.com/victoralfred/devsec/releases/download/v0.1.1/devsec_Windows_x86_64.zip
   ```

3. **Scanner Dependencies** (optional, for full functionality):
   - [Gitleaks](https://github.com/gitleaks/gitleaks/releases) - Secret detection
   - [Semgrep](https://github.com/returntocorp/semgrep/releases) - SAST scanning
   - [Trivy](https://github.com/aquasecurity/trivy/releases) - Vulnerability scanning

#### Step 2: Transfer Files

Transfer the downloaded files to your air-gapped environment using approved methods (USB drive, secure file transfer, etc.).

#### Step 3: Install DevSec Binary

On each Bamboo server and remote agent:

```bash
# Extract the binary
tar -xzf devsec_Linux_x86_64.tar.gz

# Move to a standard location
sudo mv devsec /usr/local/bin/
sudo chmod +x /usr/local/bin/devsec

# Verify installation
devsec version
```

**Recommended locations:**
- Linux/macOS: `/usr/local/bin/devsec`
- Windows: `C:\Program Files\devsec\devsec.exe`

#### Step 4: Install Scanner Dependencies

Install the scanner binaries on each agent:

```bash
# Gitleaks
tar -xzf gitleaks_*.tar.gz
sudo mv gitleaks /usr/local/bin/

# Trivy
tar -xzf trivy_*.tar.gz
sudo mv trivy /usr/local/bin/

# Semgrep (requires Python)
pip install semgrep
# Or download standalone binary from releases
```

#### Step 5: Install Plugin

1. Upload the JAR file to Bamboo via **Administration > Manage apps > Upload app**

2. Configure tasks to use the pre-installed binary path (see Configuration section)

## Configuration

### Adding DevSec Task to a Build Plan

1. Edit your build plan
2. Add a new task: **DevSec Security Scan**
3. Configure the task options:

### Task Configuration Options

| Option | Description | Default |
|--------|-------------|---------|
| **Binary Path** | Path to DevSec binary (for offline use) | Auto-download |
| **DevSec Version** | Version to auto-download | `latest` |
| **Gitleaks** | Enable secret detection | Enabled |
| **Semgrep** | Enable SAST scanning | Enabled |
| **Trivy** | Enable vulnerability scanning | Enabled |
| **OSV** | Enable dependency vulnerability scanning | Disabled |
| **Policy Evaluation** | Enable OPA policy checks | Enabled |
| **Fail on Severity** | Minimum severity to fail build | `high` |
| **Compliance Frameworks** | SOC2, ISO27001, GDPR | None |
| **Report Format** | Output format (json, markdown, sarif) | `json` |
| **Report Output** | Report file name | `security-report.json` |
| **Timeout** | Pipeline execution timeout | `30m` |
| **Fail Fast** | Stop on first scanner failure | Disabled |

### Offline Configuration

For air-gapped environments, specify the binary path:

1. In task configuration, set **Binary Path** to your installed location:
   - Linux: `/usr/local/bin/devsec`
   - Windows: `C:\Program Files\devsec\devsec.exe`

2. Leave **DevSec Version** empty or set to match your installed version

### Jira Integration

To enable Jira integration:

1. Configure Application Link between Bamboo and Jira:
   - Go to **Administration > Application Links**
   - Add your Jira instance
   - Configure OAuth authentication

2. Once linked, the Security Report tab will show "Create Jira Issue" buttons for each finding

## Usage

### Viewing Security Reports

After a build completes with the DevSec task:

1. Navigate to the build result
2. Click the **Security** tab in the results menu
3. View the summary cards showing findings by severity
4. Review individual findings in the table

### Understanding Results

**Severity Levels:**
- **Critical** - Immediate action required (e.g., exposed secrets, critical vulnerabilities)
- **High** - Should be addressed promptly
- **Medium** - Plan to remediate in near term
- **Low** - Address when convenient
- **Info** - Informational findings

**Summary Cards:**
- Show count of unique findings per severity
- Total shows deduplicated count across all scanners

**Findings Table:**
- Displays unique findings sorted by severity
- Shows scanner source, location, and rule ID
- Jira column shows linked issues or create button

### Build Failure Conditions

The build will fail if:
- Policy evaluation is enabled AND
- Findings are detected at or above the configured severity threshold

Example: If "Fail on Severity" is set to `high`, the build fails if any Critical or High severity findings are detected.

## Troubleshooting

### Binary Not Found

**Error:** `DevSec binary not found`

**Solutions:**
1. Ensure the binary is installed and executable
2. Check the binary path in task configuration
3. Verify the binary is accessible by the Bamboo agent user

### Scanner Not Available

**Error:** `Scanner X not found`

**Solutions:**
1. Install the required scanner binary (gitleaks, semgrep, trivy)
2. Ensure it's in the system PATH
3. Verify permissions allow the Bamboo agent to execute it

### Report Not Appearing

**Issue:** Security tab shows "No report available"

**Solutions:**
1. Check build logs for DevSec task output
2. Verify report generation is enabled in task config
3. Ensure the report file was created in the working directory
4. Check that the report format is set to `json`

### Remote Agent Issues

**Issue:** Report not syncing from remote agent

**Solutions:**
1. Verify the agent has network connectivity to the server
2. Check agent logs for synchronization errors
3. Ensure the plugin is installed on the agent

### Permission Denied

**Issue:** 403 error when viewing security report

**Solutions:**
1. Verify you have READ permission on the build plan
2. Log out and log back in to refresh permissions
3. Contact your Bamboo administrator

## Development

### Building from Source

```bash
# Clone the repository
git clone https://github.com/victoralfred/devsec_bamboo_task.git
cd devsec_bamboo_task

# Set Java 21
export JAVA_HOME=/path/to/jdk-21
export PATH=$JAVA_HOME/bin:$PATH

# Build the plugin
atlas-mvn clean package -DskipTests

# The JAR will be at target/devsec-bamboo-plugin-1.0.0.jar
```

### Running Bamboo with Plugin

```bash
# Start Bamboo with the plugin loaded
atlas-run

# Access at http://localhost:6990/bamboo
```

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Related Projects

- [DevSec CLI](https://github.com/victoralfred/devsec) - The underlying security pipeline tool
- [Gitleaks](https://github.com/gitleaks/gitleaks) - Secret detection
- [Semgrep](https://github.com/returntocorp/semgrep) - SAST scanner
- [Trivy](https://github.com/aquasecurity/trivy) - Vulnerability scanner

## Support

- **Issues:** [GitHub Issues](https://github.com/victoralfred/devsec_bamboo_task/issues)
- **Documentation:** [DevSec Docs](https://github.com/victoralfred/devsec#readme)

## Changelog

### v1.0.0 (2025-12-27)
- Initial stable release for Bamboo 12.x
- Security scanners: Gitleaks, Semgrep, Trivy, OSV
- Policy evaluation with severity thresholds
- Compliance mapping: SOC2, ISO27001, GDPR
- Security Report tab with AUI-aligned styling
- Jira integration for issue tracking
- Full remote agent support
- Authentication enforcement for security reports
