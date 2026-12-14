package com.kidsklub.catalog.repository;

import com.kidsklub.catalog.domain.ArtCategory;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArtCategoryRepository extends JpaRepository<ArtCategory, Long> {

    Optional<ArtCategory> findBySlug(String slug);

    Optional<ArtCategory> findByPublicId(UUID publicId);

    List<ArtCategory> findByParentIsNullOrderByDisplayOrderAsc();

    List<ArtCategory> findByParentIsNullAndActiveTrueOrderByDisplayOrderAsc();

    List<ArtCategory> findByParentIdOrderByDisplayOrderAsc(Long parentId);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    long countByParentId(Long parentId);

    @Query("SELECT COUNT(c) FROM ArtCategory c")
    long countAllCategories();

    @Query("SELECT COUNT(c) FROM ArtCategory c WHERE c.active = true")
    long countActiveCategories();

    @Query("SELECT c.id FROM ArtCategory c WHERE c.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") UUID publicId);
}