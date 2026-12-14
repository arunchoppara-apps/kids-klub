package com.kidsklub.ai.repository;

import com.kidsklub.ai.domain.PromptTemplate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromptTemplateRepository extends JpaRepository<PromptTemplate, Long> {

    Optional<PromptTemplate> findByTemplateKeyAndActiveTrue(String templateKey);

    Optional<PromptTemplate> findByTemplateKeyAndTemplateVersion(String templateKey, int templateVersion);
}