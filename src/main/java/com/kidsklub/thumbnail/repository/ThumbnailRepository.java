package com.kidsklub.thumbnail.repository;

import com.kidsklub.thumbnail.domain.Thumbnail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ThumbnailRepository extends JpaRepository<Thumbnail, Long> {}