package com.kidsklub.script.repository;

import com.kidsklub.script.domain.ContentScript;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentScriptRepository extends JpaRepository<ContentScript, Long> {

    Optional<ContentScript> findByProjectIdAndActiveTrue(Long projectId);
}