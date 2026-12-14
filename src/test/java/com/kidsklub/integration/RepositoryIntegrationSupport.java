package com.kidsklub.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.ContentType;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicSource;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.script.domain.ContentScript;
import com.kidsklub.script.domain.SceneType;
import com.kidsklub.script.domain.ScriptStatus;
import com.kidsklub.script.domain.VideoScene;
import com.kidsklub.script.repository.ContentScriptRepository;
import com.kidsklub.video.domain.ProjectStatus;
import com.kidsklub.video.domain.ProjectType;
import com.kidsklub.video.domain.VideoFormat;
import com.kidsklub.video.domain.VideoProject;
import com.kidsklub.video.domain.VideoTemplate;
import com.kidsklub.video.repository.VideoProjectRepository;
import com.kidsklub.video.repository.VideoTemplateRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

public abstract class RepositoryIntegrationSupport {

    @Autowired
    protected ArtCategoryRepository artCategoryRepository;

    @Autowired
    protected ArtTopicRepository artTopicRepository;

    @Autowired
    protected VideoTemplateRepository videoTemplateRepository;

    @Autowired
    protected VideoProjectRepository videoProjectRepository;

    @Autowired
    protected VideoJobRepository videoJobRepository;

    @Autowired
    protected VideoJobStepRepository videoJobStepRepository;

    @Autowired
    protected ContentScriptRepository contentScriptRepository;

    @Autowired
    protected EntityManager entityManager;

    protected void topicDuplicateUniqueConstraint() {
        ArtCategory category = newCategory("dup-cat", "Dup Cat");
        artCategoryRepository.saveAndFlush(category);
        saveTopic(category, "key one", "one");
        try {
            saveTopic(category, "key one", "two");
            entityManager.flush();
            throw new AssertionError("expected unique violation");
        } catch (DataIntegrityViolationException expected) {
            assertThat(expected).isNotNull();
        }
    }

    protected void activeProjectGuardAllowsMultipleNulls() {
        VideoTemplate template = defaultTemplate();
        videoTemplateRepository.saveAndFlush(template);
        VideoProject p1 = project(template, "p1");
        VideoProject p2 = project(template, "p2");
        videoProjectRepository.saveAllAndFlush(java.util.List.of(p1, p2));

        VideoJob j1 = job(p1, null);
        VideoJob j2 = job(p2, null);
        videoJobRepository.saveAllAndFlush(java.util.List.of(j1, j2));
        assertThat(j1.getActiveProjectGuard()).isNull();
        assertThat(j2.getActiveProjectGuard()).isNull();
    }

    protected void activeProjectGuardRejectsSecondActiveJob() {
        VideoTemplate template = defaultTemplate();
        videoTemplateRepository.saveAndFlush(template);
        VideoProject project = project(template, "guard");
        videoProjectRepository.saveAndFlush(project);

        VideoJob first = job(project, project.getId());
        videoJobRepository.saveAndFlush(first);
        try {
            videoJobRepository.saveAndFlush(job(project, project.getId()));
            entityManager.flush();
            throw new AssertionError("expected guard violation");
        } catch (DataIntegrityViolationException expected) {
            assertThat(expected).isNotNull();
        }
    }

    protected void conditionalClaimUpdate() {
        VideoTemplate template = defaultTemplate();
        videoTemplateRepository.saveAndFlush(template);
        VideoProject project = project(template, "claim");
        videoProjectRepository.saveAndFlush(project);
        VideoJob job = job(project, null);
        videoJobRepository.saveAndFlush(job);

        VideoJobStep step = new VideoJobStep();
        step.setJob(job);
        step.setStepType(com.kidsklub.job.domain.JobStepType.SCRIPT_GENERATION);
        step.setStepOrder(1);
        step.setResourceClass(ResourceClass.LIGHT);
        step.setStatus(StepStatus.READY);
        step.setProgressPercent(0);
        videoJobStepRepository.saveAndFlush(step);

        Long stepId = step.getId();
        long versionAtClaim = step.getVersion();
        int first = videoJobStepRepository.claimStep(
                stepId,
                versionAtClaim,
                StepStatus.READY,
                StepStatus.RUNNING,
                "host:1",
                Instant.now().plusSeconds(120),
                Instant.now());
        assertThat(first).isEqualTo(1);
        VideoJobStep claimed =
                videoJobStepRepository.findById(stepId).orElseThrow();
        assertThat(claimed.getStatus()).isEqualTo(StepStatus.RUNNING);

        int second = videoJobStepRepository.claimStep(
                stepId,
                versionAtClaim,
                StepStatus.READY,
                StepStatus.RUNNING,
                "host:2",
                Instant.now().plusSeconds(120),
                Instant.now());
        assertThat(second).isEqualTo(0);
    }

    protected void optimisticLockingOnVideoProject() {
        VideoTemplate template = defaultTemplate();
        videoTemplateRepository.saveAndFlush(template);
        VideoProject project = project(template, "ol");
        videoProjectRepository.saveAndFlush(project);

        Long projectId = project.getId();
        VideoProject first = videoProjectRepository.findById(projectId).orElseThrow();
        entityManager.detach(first);
        VideoProject second = videoProjectRepository.findById(projectId).orElseThrow();
        entityManager.detach(second);
        first.setWorkingTitle("A");
        second.setWorkingTitle("B");
        videoProjectRepository.saveAndFlush(first);
        Assertions.assertThatThrownBy(() -> videoProjectRepository.saveAndFlush(second))
                .isInstanceOf(org.springframework.orm.ObjectOptimisticLockingFailureException.class);
    }

    protected void scriptCascadeToScenes() {
        VideoTemplate template = defaultTemplate();
        videoTemplateRepository.saveAndFlush(template);
        VideoProject project = project(template, "script");
        videoProjectRepository.saveAndFlush(project);

        ContentScript script = new ContentScript();
        script.setProjectId(project.getId());
        script.setProjectVersion(1);
        script.setStatus(ScriptStatus.GENERATED);
        script.setSource("AI");
        script.setLanguage("en-US");
        script.setObjective("draw");
        script.setIntroNarration("hi");
        script.setOutroNarration("bye");
        script.setYtTitle("title");
        script.setYtDescription("desc");
        script.setYtTags("tag");
        script.setDocumentJson("{}");
        VideoScene scene = new VideoScene();
        scene.setScript(script);
        scene.setSceneOrder(1);
        scene.setSceneType(SceneType.INTRO);
        scene.setTitle("Intro");
        scene.setNarration("n");
        scene.setTargetDurationMs(1000);
        script.getScenes().add(scene);
        contentScriptRepository.saveAndFlush(script);

        entityManager.clear();
        ContentScript reloaded = contentScriptRepository.findById(script.getId()).orElseThrow();
        assertThat(reloaded.getScenes()).hasSize(1);
    }

    protected void topicPagination() {
        ArtCategory category = newCategory("page-cat", "Page");
        artCategoryRepository.saveAndFlush(category);
        for (int i = 0; i < 3; i++) {
            saveTopic(category, "topic-" + i, "Topic " + i);
        }
        var page = artTopicRepository.findByCategoryIdAndStatus(
                category.getId(), TopicStatus.READY, PageRequest.of(0, 2));
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
    }

    private ArtCategory newCategory(String slug, String name) {
        ArtCategory category = new ArtCategory();
        category.setSlug(slug);
        category.setName(name);
        category.setContentType(ContentType.DRAWING);
        category.setDisplayOrder(1);
        category.setActive(true);
        return category;
    }

    private void saveTopic(ArtCategory category, String normalizedKey, String title) {
        ArtTopic topic = new ArtTopic();
        topic.setCategory(category);
        topic.setNormalizedKey(normalizedKey);
        topic.setTitle(title);
        topic.setDifficulty(Difficulty.EASY);
        topic.setAgeGroup(AgeGroup.AGE_3_5);
        topic.setStatus(TopicStatus.READY);
        topic.setSource(TopicSource.MANUAL);
        artTopicRepository.saveAndFlush(topic);
    }

    private VideoTemplate defaultTemplate() {
        VideoTemplate template = new VideoTemplate();
        template.setPublicId(UUID.fromString("00000000-0000-0000-0000-000000000199"));
        template.setName("IT Template " + UUID.randomUUID());
        template.setFormat(VideoFormat.SHORT);
        template.setWidth(1080);
        template.setHeight(1920);
        template.setFps(30);
        template.setMinDurationSec(20);
        template.setMaxDurationSec(60);
        template.setSettingsJson("{}");
        template.setDefault(true);
        template.setActive(true);
        return template;
    }

    private VideoProject project(VideoTemplate template, String title) {
        VideoProject project = new VideoProject();
        project.setTemplate(template);
        project.setProjectType(ProjectType.SINGLE);
        project.setFormat(VideoFormat.SHORT);
        project.setStatus(ProjectStatus.DRAFT);
        project.setCurrentVersion(1);
        project.setWorkingTitle(title);
        return project;
    }

    private VideoJob job(VideoProject project, Long activeGuard) {
        VideoJob job = new VideoJob();
        job.setProjectId(project.getId());
        job.setProjectVersion(1);
        job.setJobType(JobType.PRODUCTION);
        job.setStatus(JobStatus.QUEUED);
        job.setProgressPercent(0);
        job.setActiveProjectGuard(activeGuard);
        job.setRequestedBy("test");
        return job;
    }
}