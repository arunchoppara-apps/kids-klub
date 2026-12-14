package com.kidsklub.video.service;

import com.kidsklub.catalog.api.TopicLifecycleApi;
import com.kidsklub.job.api.CreateJobCommand;
import com.kidsklub.job.api.JobApi;
import com.kidsklub.job.api.JobRef;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.video.domain.ProjectStatus;
import com.kidsklub.video.domain.ProjectStatusMachine;
import com.kidsklub.video.domain.VideoProject;
import com.kidsklub.video.repository.VideoProjectRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoProductionService {

    private final VideoProjectRepository projectRepository;
    private final VideoProjectService projectService;
    private final JobApi jobApi;
    private final TopicLifecycleApi topicLifecycle;

    public VideoProductionService(
            VideoProjectRepository projectRepository,
            VideoProjectService projectService,
            JobApi jobApi,
            TopicLifecycleApi topicLifecycle) {
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.jobApi = jobApi;
        this.topicLifecycle = topicLifecycle;
    }

    @Transactional
    public JobRef startProduction(long projectId, String actorUsername) {
        VideoProject project =
                projectRepository.findById(projectId).orElseThrow(() -> new IllegalArgumentException("Project not found"));
        return startProduction(project, actorUsername);
    }

    @Transactional
    public JobRef startFromTopic(VideoProjectService.CreateProjectCommand createCommand, String actorUsername) {
        VideoProject project = projectService.create(createCommand);
        return startProduction(project, createCommand.topicPublicId(), actorUsername);
    }

    @Transactional
    public JobRef startProduction(VideoProject project, String actorUsername) {
        return startProduction(project, null, actorUsername);
    }

    private JobRef startProduction(VideoProject project, UUID topicPublicId, String actorUsername) {
        ProjectStatusMachine.assertTransition(project.getStatus(), ProjectStatus.IN_PRODUCTION);
        project.setStatus(ProjectStatus.IN_PRODUCTION);
        project.setCurrentVersion(project.getCurrentVersion() + 1);
        projectRepository.save(project);
        JobRef job = jobApi.createJob(new CreateJobCommand(
                project.getId(),
                project.getCurrentVersion(),
                JobType.PRODUCTION,
                5,
                actorUsername,
                null));
        if (topicPublicId == null) {
            throw new IllegalStateException("Topic public id required for lifecycle");
        }
        topicLifecycle.markInProduction(topicPublicId, actorUsername);
        return job;
    }
}