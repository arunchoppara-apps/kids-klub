package com.kidsklub.job.service;

import com.kidsklub.shared.config.KidsKlubProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ResourceGuard {

    private static final Logger log = LoggerFactory.getLogger(ResourceGuard.class);

    private final Path scratchDir;
    private final long minFreeBytes;

    public ResourceGuard(KidsKlubProperties properties) {
        this.scratchDir = Path.of(properties.worker().scratchDir());
        this.minFreeBytes = parseDataSize(properties.worker().minFreeDisk());
    }

    public boolean ok() {
        if (!hasFreeDisk()) {
            return false;
        }
        if (!heapWithinLimit()) {
            return false;
        }
        if (!loadWithinLimit()) {
            return false;
        }
        return true;
    }

    private boolean hasFreeDisk() {
        try {
            Path dir = Files.createDirectories(scratchDir);
            long usable = dir.toFile().getUsableSpace();
            return usable >= minFreeBytes;
        } catch (IOException ex) {
            log.warn("Scratch directory not usable: {}", ex.getMessage());
            return false;
        }
    }

    private boolean heapWithinLimit() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        long max = rt.maxMemory();
        if (max <= 0) {
            return true;
        }
        return used <= (long) (max * 0.85);
    }

    private boolean loadWithinLimit() {
        try {
            com.sun.management.OperatingSystemMXBean bean =
                    (com.sun.management.OperatingSystemMXBean)
                            java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            double load = bean.getSystemLoadAverage();
            if (load < 0) {
                return true;
            }
            int cpus = Runtime.getRuntime().availableProcessors();
            return load <= cpus * 1.5;
        } catch (RuntimeException | LinkageError ex) {
            return true;
        }
    }

    static long parseDataSize(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        String trimmed = value.trim().toUpperCase();
        long multiplier = 1;
        if (trimmed.endsWith("GB")) {
            multiplier = 1024L * 1024 * 1024;
            trimmed = trimmed.substring(0, trimmed.length() - 2).trim();
        } else if (trimmed.endsWith("MB")) {
            multiplier = 1024L * 1024;
            trimmed = trimmed.substring(0, trimmed.length() - 2).trim();
        } else if (trimmed.endsWith("KB")) {
            multiplier = 1024L;
            trimmed = trimmed.substring(0, trimmed.length() - 2).trim();
        }
        return Long.parseLong(trimmed) * multiplier;
    }
}