package com.kidsklub.integration.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.job.api.CreateJobCommand;
import com.kidsklub.job.api.JobApi;
import com.kidsklub.job.api.JobQueryApi;
import com.kidsklub.job.api.JobRef;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.job.service.DatabaseTimeService;
import com.kidsklub.job.service.StepClaimer;
import com.kidsklub.job.service.StepCompletionService;
import com.kidsklub.job.service.StepExecutor;
import com.kidsklub.job.service.StaleLeaseRecovery;
import com.kidsklub.shared.exception.ConflictException;
import com.kidsklub.video.domain.ProjectStatus;
import com.kidsklub.video.domain.ProjectType;
import com.kidsklub.video.domain.VideoFormat;
import com.kidsklub.video.domain.VideoProject;
import com.kidsklub.video.domain.VideoTemplate;
import com.kidsklub.video.repository.VideoProjectRepository;
import com.kidsklub.video.repository.VideoTemplateRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
public abstract class JobEngineIntegrationSupport {

    @Autowired
    protected JobApi jobApi;

    @Autowired
    protected JobQueryApi jobQuery;

    @Autowired
    protected VideoJobRepository jobRepository;

    @Autowired
    protected VideoJobStepRepository stepRepository;

    @Autowired
    protected VideoProjectRepository projectRepository;

    @Autowired
    protected VideoTemplateRepository templateRepository;

    @Autowired
    protected StepClaimer claimer;

    @Autowired
    protected StepExecutor stepExecutor;

    @Autowired
    protected StaleLeaseRecovery staleLeaseRecovery;

    @Autowired
    protected DatabaseTimeService databaseTime;

    @Autowired
    protected StepCompletionService completionService;

    @Autowired
    protected TestScriptHandler testScriptHandler;

    protected VideoProject project() {
        VideoTemplate template = templateRepository
                .findByFormatAndIsDefaultTrueAndActiveTrue(VideoFormat.SHORT)
                .orElseGet(this::seedTemplate);
        VideoProject project = new VideoProject();
        project.setTemplate(template);
        project.setProjectType(ProjectType.SINGLE);
        project.setFormat(VideoFormat.SHORT);
        project.setStatus(ProjectStatus.DRAFT);
        project.setCurrentVersion(1);
        project.setWorkingTitle("IT project " + UUID.randomUUID());
        return projectRepository.saveAndFlush(project);
    }

    private VideoTemplate seedTemplate() {
        VideoTemplate t = new VideoTemplate();
        t.setName("IT-" + UUID.randomUUID());
        t.setFormat(VideoFormat.SHORT);
        t.setWidth(1080);
        t.setHeight(1920);
        t.setFps(30);
        t.setMinDurationSec(20);
        t.setMaxDurationSec(60);
        t.setSettingsJson("{}");
        t.setDefault(true);
        t.setActive(true);
        return templateRepository.saveAndFlush(t);
    }

    protected JobRef createProductionJob(VideoProject project) {
        return jobApi.createJob(new CreateJobCommand(
                project.getId(), project.getCurrentVersion(), JobType.PRODUCTION, 5, "it", null));
    }

    protected void runUntilJobDone(UUID jobPublicId, long timeoutSec) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutSec * 1000;
        while (System.currentTimeMillis() < deadline) {
            JobStatus status = jobQuery.status(jobPublicId).status();
            if (status == JobStatus.SUCCEEDED || status == JobStatus.FAILED || status == JobStatus.CANCELLED) {
                return;
            }
            dispatchOnce();
            Thread.sleep(200);
        }
        Assertions.fail("Timed out waiting for job " + jobPublicId);
    }

    protected void dispatchOnce() {
        var claimed = claimer.tryClaim(ResourceClass.LIGHT);
        claimed.ifPresent(c -> {
            CountDownLatch latch = new CountDownLatch(1);
            stepExecutor.submit(c, latch::countDown);
            try {
                latch.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
    }

    protected void claimRaceExactlyOne() throws InterruptedException {
        VideoProject project = project();
        createProductionJob(project);
        VideoJobStep step = stepRepository.findAll().stream()
                .filter(s -> s.getStatus() == StepStatus.READY)
                .findFirst()
                .orElseThrow();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger wins = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        for (int i = 0; i < 2; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    var claim = claimer.tryClaim(ResourceClass.LIGHT);
                    if (claim.isPresent() && claim.get().step().getId().equals(step.getId())) {
                        wins.incrementAndGet();
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await(10, TimeUnit.SECONDS);
        pool.shutdownNow();
        assertThat(wins.get()).isEqualTo(1);
    }

    protected void duplicateCreateRejected() {
        VideoProject project = project();
        createProductionJob(project);
        Assertions.assertThatThrownBy(() -> createProductionJob(project)).isInstanceOf(ConflictException.class);
    }

}