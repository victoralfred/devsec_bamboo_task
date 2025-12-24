package com.devsec.bamboo.task;

import com.atlassian.bamboo.v2.build.agent.capability.CapabilityDefaultsHelper;
import com.atlassian.bamboo.v2.build.agent.capability.CapabilitySet;
import org.jetbrains.annotations.NotNull;

/**
 * Provides default capability requirements for the DevSec task.
 * This helper is optional - DevSec will download its own binary if needed.
 */
public class DevSecCapabilityDefaultsHelper implements CapabilityDefaultsHelper {

    @NotNull
    @Override
    public CapabilitySet addDefaultCapabilities(@NotNull CapabilitySet capabilitySet) {
        // No required capabilities since we auto-download the binary
        return capabilitySet;
    }
}
