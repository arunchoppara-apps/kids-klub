package com.kidsklub.video.service;

import com.kidsklub.audio.repository.VoiceProfileRepository;
import com.kidsklub.catalog.api.TopicQueryApi;
import com.kidsklub.video.domain.ProjectStatus;
import com.kidsklub.video.domain.ProjectType;
import com.kidsklub.video.domain.VideoFormat;
import com.kidsklub.video.domain.VideoProject;
import com.kidsklub.video.domain.VideoTemplate;
import com.kidsklub.video.repository.VideoProjectRepository;
import com.kidsklub.video.repository.VideoTemplateRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoProjectService {

    public record CreateProjectCommand(
            UUID topicPublicId, VideoFormat format, UUID templatePublicId, UUID voicePublicId, String workingTitle) {}

    private final TopicQueryApi topicQuery;
    private final VideoTemplateRepository templateRepository;
    private final VoiceProfileRepository voiceProfileRepository;
    private final VideoProjectRepository projectRepository;

    public VideoProjectService(
            TopicQueryApi topicQuery,
            VideoTemplateRepository templateRepository,
            VoiceProfileRepository voiceProfileRepository,
            VideoProjectRepository projectRepository) {
        this.topicQuery = topicQuery;
        this.templateRepository = templateRepository;
        this.voiceProfileRepository = voiceProfileRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public VideoProject create(CreateProjectCommand command) {
        var topic = topicQuery
                .productionRef(command.topicPublicId())
                .orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        VideoTemplate template = resolveTemplate(command.format(), command.templatePublicId());
        VideoProject project = new VideoProject();
        project.setTopicId(topic.topicId());
        project.setCategoryId(topic.categoryId());
        project.setProjectType(ProjectType.SINGLE);
        project.setFormat(command.format());
        project.setTemplate(template);
        project.setStatus(ProjectStatus.DRAFT);
        project.setCurrentVersion(0);
        project.setWorkingTitle(
                command.workingTitle() != null && !command.workingTitle().isBlank()
                        ? command.workingTitle()
                        : topic.title());
        if (command.voicePublicId() != null) {
            voiceProfileRepository.findByPublicId(command.voicePublicId()).ifPresent(v -> project.setVoiceProfileId(v.getId()));
        } else {
            voiceProfileRepository.findByIsDefaultTrueAndActiveTrue().ifPresent(v -> project.setVoiceProfileId(v.getId()));
        }
        return projectRepository.save(project);
    }

    private VideoTemplate resolveTemplate(VideoFormat format, UUID templatePublicId) {
        if (templatePublicId != null) {
            return templateRepository
                    .findByPublicId(templatePublicId)
                    .orElseThrow(() -> new IllegalArgumentException("Template not found"));
        }
        return templateRepository.findByFormatAndIsDefaultTrueAndActiveTrue(format).orElseThrow(
                () -> new IllegalArgumentException("No default template for format " + format));
    }
}