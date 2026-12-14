package com.kidsklub.job.api;

import java.util.UUID;

public record JobRef(long jobId, UUID publicId) {}