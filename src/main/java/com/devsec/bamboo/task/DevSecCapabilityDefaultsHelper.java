package com.devsec.bamboo.task;

import com.atlassian.bamboo.v2.build.agent.capability.CapabilityDefaultsHelper;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.HashMap;

/**
 * Provides default capability requirements for the DevSec task.
 * This helper is optional - DevSec will download its own binary if needed.
 */
public class DevSecCapabilityDefaultsHelper implements CapabilityDefaultsHelper {

    @NotNull
    @Override
    public Map<String, String> getDefaultCapabilities() {
        // No required capabilities since we auto-download the binary
        return new HashMap<>();
    }
}
