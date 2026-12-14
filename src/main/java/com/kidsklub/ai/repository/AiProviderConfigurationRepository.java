package com.kidsklub.ai.repository;

import com.kidsklub.ai.domain.AiProviderConfiguration;
import com.kidsklub.ai.domain.Capability;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiProviderConfigurationRepository extends JpaRepository<AiProviderConfiguration, Long> {

    List<AiProviderConfiguration> findByCapabilityAndEnabledTrueOrderByPriorityAsc(Capability capability);
}