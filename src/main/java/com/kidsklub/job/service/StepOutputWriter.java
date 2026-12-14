package com.kidsklub.job.service;

import com.kidsklub.job.api.StepResult;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;

/** Optional domain writes performed inside the completion transaction (fencing). */
public interface StepOutputWriter {

    void writeOutputs(VideoJob job, VideoJobStep step, StepResult result);
}