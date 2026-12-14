package com.kidsklub.settings.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.kidsklub.settings.domain.ApplicationConfiguration;
import com.kidsklub.settings.domain.ConfigValueType;
import com.kidsklub.settings.repository.ApplicationConfigurationRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(MockitoExtension.class)
class AppSettingsServiceTest {

  @Mock
  private ApplicationConfigurationRepository repository;

  @Test
  void dbOverridesYamlDefaults() {
    ApplicationConfiguration row = new ApplicationConfiguration();
    row.setConfigKey("feature.gate.artwork-review");
    row.setConfigValue("false");
    row.setValueType(ConfigValueType.BOOLEAN);
    row.setEditable(true);
    when(repository.findAll()).thenReturn(List.of(row));

    MockEnvironment env = new MockEnvironment();
    env.setProperty("kidsklub.settings.feature.gate.artwork-review", "true");

    AppSettingsService settings =
        new AppSettingsService(repository, env, new ConfigSecretKeyValidator());
    assertThat(settings.getBoolean("feature.gate.artwork-review")).isFalse();
  }
}