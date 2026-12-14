package com.kidsklub.worker.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "worker_node",
        uniqueConstraints = @UniqueConstraint(name = "uk_worker_node", columnNames = {"node_id"}))
@Getter
@Setter
public class WorkerNode extends SimpleEntity {

    @Column(name = "node_id", nullable = false, length = 100)
    private String nodeId;

    @Column(nullable = false, length = 40)
    private String roles;

    @Column(name = "app_version", nullable = false, length = 40)
    private String appVersion;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "heartbeat_at", nullable = false)
    private Instant heartbeatAt;

    @Column(name = "free_scratch_bytes")
    private Long freeScratchBytes;

    @Column(name = "running_steps", nullable = false)
    private int runningSteps;

    @Column(nullable = false, length = 20)
    private String status;
}