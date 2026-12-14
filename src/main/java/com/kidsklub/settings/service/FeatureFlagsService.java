package com.kidsklub.settings.service;

import com.kidsklub.settings.api.AppSettings;
import com.kidsklub.settings.domain.ApplicationConfiguration;
import com.kidsklub.settings.domain.ConfigValueType;
import com.kidsklub.settings.repository.ApplicationConfigurationRepository;
import com.kidsklub.shared.audit.AuditApi;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeatureFlagsService {

    private final ApplicationConfigurationRepository configurations;
    private final AppSettings appSettings;
    private final AuditApi auditApi;

    public FeatureFlagsService(
            ApplicationConfigurationRepository configurations,
            AppSettings appSettings,
            AuditApi auditApi) {
        this.configurations = configurations;
        this.appSettings = appSettings;
        this.auditApi = auditApi;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<ApplicationConfiguration> listFeatureFlags() {
        return configurations.findByCategoryOrderByConfigKey("FEATURE").stream()
                .filter(c -> c.getValueType() == ConfigValueType.BOOLEAN)
                .toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void toggle(String configKey, boolean enabled, String actorUsername) {
        ApplicationConfiguration row =
                configurations
                        .findByConfigKey(configKey)
                        .orElseThrow(() -> new IllegalArgumentException("Unknown config key"));
        if (!"FEATURE".equals(row.getCategory()) || !row.isEditable()) {
            throw new IllegalArgumentException("Not an editable feature flag");
        }
        String value = Boolean.toString(enabled);
        appSettings.saveOverride(configKey, value, actorUsername);
        auditApi.featureFlagChanged(actorUsername, configKey, value);
    }
}