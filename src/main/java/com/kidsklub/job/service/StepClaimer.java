package com.kidsklub.job.service;

import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StepClaimer {

    public record ClaimedStep(VideoJobStep step, String leaseOwner, Instant leaseExpiresAt, int attempt) {}

    private final VideoJobStepRepository stepRepository;
    private final DatabaseTimeService databaseTime;
    private final KidsKlubProperties properties;
    private final ResourceGuard resourceGuard;
    private final WorkerIdentity workerIdentity;

    public StepClaimer(
            VideoJobStepRepository stepRepository,
            DatabaseTimeService databaseTime,
            KidsKlubProperties properties,
            ResourceGuard resourceGuard,
            WorkerIdentity workerIdentity) {
        this.stepRepository = stepRepository;
        this.databaseTime = databaseTime;
        this.properties = properties;
        this.resourceGuard = resourceGuard;
        this.workerIdentity = workerIdentity;
    }

    @Transactional
    public Optional<ClaimedStep> tryClaim(ResourceClass resourceClass) {
        if (resourceClass == ResourceClass.HEAVY && !resourceGuard.ok()) {
            return Optional.empty();
        }
        Instant now = databaseTime.now();
        List<VideoJobStep> candidates =
                stepRepository.findClaimCandidates(resourceClass, now, PageRequest.of(0, 8));
        for (VideoJobStep candidate : candidates) {
            String owner = workerIdentity.currentOwner();
            Instant leaseExpires = now.plus(properties.worker().leaseDuration());
            int updated = stepRepository.claimStep(
                    candidate.getId(),
                    candidate.getVersion(),
                    StepStatus.READY,
                    StepStatus.RUNNING,
                    owner,
                    leaseExpires,
                    now);
            if (updated == 1) {
                VideoJobStep fresh = stepRepository.findById(candidate.getId()).orElseThrow();
                return Optional.of(new ClaimedStep(fresh, owner, leaseExpires, fresh.getAttempt()));
            }
        }
        return Optional.empty();
    }
}