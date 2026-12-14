package com.kidsklub.settings.service;

import com.kidsklub.settings.api.SecretResolver;
import com.kidsklub.settings.domain.ApplicationConfiguration;
import com.kidsklub.settings.repository.ApplicationConfigurationRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsViewService {

  private static final List<String> MONITORED_SECRETS =
      List.of("OPENAI_API_KEY", "GOOGLE_CLIENT_SECRET", "SPACES_ACCESS_KEY", "SPACES_SECRET_KEY");

  private final ApplicationConfigurationRepository configurations;
  private final SecretResolver secrets;

  public SettingsViewService(ApplicationConfigurationRepository configurations, SecretResolver secrets) {
    this.configurations = configurations;
    this.secrets = secrets;
  }

  @Transactional(readOnly = true)
  public List<ApplicationConfiguration> editableConfigurations() {
    return configurations.findAll().stream().filter(ApplicationConfiguration::isEditable).toList();
  }

  public Map<String, Boolean> secretStatus() {
    Map<String, Boolean> status = new LinkedHashMap<>();
    for (String key : MONITORED_SECRETS) {
      status.put(key, secrets.isConfigured(key));
    }
    return status;
  }
}