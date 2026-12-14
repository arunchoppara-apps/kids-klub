package com.kidsklub.artwork.repository;

import com.kidsklub.artwork.domain.Artwork;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArtworkRepository extends JpaRepository<Artwork, Long> {

    Optional<Artwork> findByProjectIdAndActiveTrue(Long projectId);
}