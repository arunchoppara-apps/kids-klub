package com.kidsklub.job.service;

import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.settings.api.FeatureFlags;
import com.kidsklub.shared.config.KidsKlubProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PipelineDefinition {

    public record StepSpec(JobStepType stepType, ResourceClass resourceClass, int maxAttempts) {}

    private final FeatureFlags featureFlags;
    private final JobStepType untilStep;

    public PipelineDefinition(KidsKlubProperties properties, FeatureFlags featureFlags) {
        this.featureFlags = featureFlags;
        this.untilStep = JobStepType.valueOf(properties.pipeline().untilStep());
    }

    public List<StepSpec> stepsFor(JobType jobType) {
        List<StepSpec> full = switch (jobType) {
            case PRODUCTION, REGENERATION -> productionSteps();
            case COMPILATION -> List.of(
                    new StepSpec(JobStepType.ASSEMBLE_VIDEO, ResourceClass.HEAVY, 3),
                    new StepSpec(JobStepType.MIX_AUDIO, ResourceClass.HEAVY, 3),
                    new StepSpec(JobStepType.ASSEMBLE_VIDEO, ResourceClass.HEAVY, 3),
                    new StepSpec(JobStepType.QUALITY_VALIDATION, ResourceClass.HEAVY, 3));
            case PUBLISH -> List.of(
                    new StepSpec(JobStepType.YOUTUBE_UPLOAD, ResourceClass.IO, 5),
                    new StepSpec(JobStepType.PUBLISH_PREPARE, ResourceClass.LIGHT, 3));
        };
        return truncateForDevelopment(full);
    }

    private List<StepSpec> productionSteps() {
        List<StepSpec> steps = new ArrayList<>();
        steps.add(new StepSpec(JobStepType.SCRIPT_GENERATION, ResourceClass.LIGHT, 3));
        if (featureFlags.scriptReviewGate()) {
            steps.add(new StepSpec(JobStepType.SCRIPT_REVIEW_GATE, ResourceClass.LIGHT, 3));
        }
        steps.add(new StepSpec(JobStepType.DRAWING_PLAN, ResourceClass.LIGHT, 3));
        steps.add(new StepSpec(JobStepType.ARTWORK_GENERATION, ResourceClass.LIGHT, 3));
        if (featureFlags.artworkReviewGate()) {
            steps.add(new StepSpec(JobStepType.ARTWORK_REVIEW_GATE, ResourceClass.LIGHT, 3));
        }
        steps.add(new StepSpec(JobStepType.NARRATION, ResourceClass.LIGHT, 3));
        steps.add(new StepSpec(JobStepType.SCENE_RENDER, ResourceClass.HEAVY, 3));
        steps.add(new StepSpec(JobStepType.MIX_AUDIO, ResourceClass.HEAVY, 3));
        steps.add(new StepSpec(JobStepType.ASSEMBLE_VIDEO, ResourceClass.HEAVY, 3));
        steps.add(new StepSpec(JobStepType.QUALITY_VALIDATION, ResourceClass.HEAVY, 3));
        return steps;
    }

    /**
     * PLACEHOLDER(phase-06…11): trims the configured pipeline to {@code kidsklub.pipeline.until-step}.
     */
    private List<StepSpec> truncateForDevelopment(List<StepSpec> full) {
        List<StepSpec> trimmed = new ArrayList<>();
        for (StepSpec spec : full) {
            trimmed.add(spec);
            if (spec.stepType() == untilStep) {
                break;
            }
        }
        if (trimmed.isEmpty()) {
            throw new IllegalStateException("Pipeline must include at least one step");
        }
        return List.copyOf(trimmed);
    }

    public static int progressPercent(JobStepType current, List<StepSpec> steps) {
        if (steps.isEmpty()) {
            return 0;
        }
        int index = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).stepType() == current) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return 0;
        }
        return (int) Math.round(100.0 * index / steps.size());
    }

    public static JobStepType nextStep(JobStepType current, List<StepSpec> steps) {
        boolean found = false;
        for (StepSpec spec : steps) {
            if (found) {
                return spec.stepType();
            }
            if (spec.stepType() == current) {
                found = true;
            }
        }
        return null;
    }
}