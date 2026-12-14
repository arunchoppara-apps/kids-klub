package com.kidsklub.job.service;

import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.repository.VideoJobStepRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class JobMetrics {

    private final VideoJobStepRepository stepRepository;
    private final Map<ResourceClass, AtomicLong> queueDepth = new EnumMap<>(ResourceClass.class);
    private final Timer stepTimer;
    private final AtomicLong failureCounter = new AtomicLong();

    public JobMetrics(VideoJobStepRepository stepRepository, MeterRegistry registry) {
        this.stepRepository = stepRepository;
        for (ResourceClass resourceClass : ResourceClass.values()) {
            AtomicLong gauge = new AtomicLong();
            queueDepth.put(resourceClass, gauge);
            Gauge.builder("kidsklub.job.queue.depth", gauge, AtomicLong::get)
                    .tag("resource", resourceClass.name())
                    .register(registry);
        }
        Gauge.builder("kidsklub.job.steps.running", stepRepository, repo -> repo.countByStatus(StepStatus.RUNNING))
                .register(registry);
        this.stepTimer = Timer.builder("kidsklub.job.step.duration").register(registry);
        Gauge.builder("kidsklub.job.steps.failures", failureCounter, AtomicLong::get).register(registry);
        registry.gauge("kidsklub.job.queue.refresh", this, JobMetrics::refreshQueueDepths);
    }

    private double refreshQueueDepths() {
        for (ResourceClass resourceClass : ResourceClass.values()) {
            long count = stepRepository.countByStatusAndResourceClass(StepStatus.READY, resourceClass);
            queueDepth.get(resourceClass).set(count);
        }
        return 1;
    }

    public void recordStepDuration(long durationMs) {
        stepTimer.record(java.time.Duration.ofMillis(durationMs));
    }

    public void recordFailure() {
        failureCounter.incrementAndGet();
    }
}