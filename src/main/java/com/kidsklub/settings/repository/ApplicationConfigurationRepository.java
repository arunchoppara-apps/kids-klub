package com.kidsklub.settings.repository;

import com.kidsklub.settings.domain.ApplicationConfiguration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationConfigurationRepository extends JpaRepository<ApplicationConfiguration, Long> {

    Optional<ApplicationConfiguration> findByConfigKey(String configKey);

    List<ApplicationConfiguration> findByCategoryOrderByConfigKey(String category);
}