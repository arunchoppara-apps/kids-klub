package com.kidsklub.spike.artwork;

public record SpikeRunMetrics(
        String mode,
        boolean liveRun,
        String model,
        int totalCandidates,
        int validCandidates,
        double validRatePercent,
        double totalCostUsd) {}