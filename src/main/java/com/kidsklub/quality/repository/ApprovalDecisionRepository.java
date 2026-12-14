package com.kidsklub.quality.repository;

import com.kidsklub.quality.domain.ApprovalDecision;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalDecisionRepository extends JpaRepository<ApprovalDecision, Long> {

    List<ApprovalDecision> findByProjectIdOrderByDecidedAtDesc(Long projectId);
}