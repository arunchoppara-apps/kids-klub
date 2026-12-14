package com.kidsklub.publishing.repository;

import com.kidsklub.publishing.domain.OAuthCredential;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthCredentialRepository extends JpaRepository<OAuthCredential, Long> {

    Optional<OAuthCredential> findByChannelId(Long channelId);
}