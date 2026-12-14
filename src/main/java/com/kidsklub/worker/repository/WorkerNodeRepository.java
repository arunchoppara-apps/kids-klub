package com.kidsklub.worker.repository;

import com.kidsklub.worker.domain.WorkerNode;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkerNodeRepository extends JpaRepository<WorkerNode, Long> {

    Optional<WorkerNode> findByNodeId(String nodeId);
}