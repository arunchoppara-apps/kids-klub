package com.kidsklub.job.service;

import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.shared.config.ConditionalOnWorkerRole;
import com.kidsklub.shared.config.KidsKlubProperties;
import jakarta.annotation.PreDestroy;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnWorkerRole
public class JobDispatcher {

    private final StepClaimer claimer;
    private final StepExecutor executor;
    private final KidsKlubProperties properties;
    private final Map<ResourceClass, Semaphore> semaphores = new EnumMap<>(ResourceClass.class);
    private final Map<ResourceClass, ThreadPoolTaskExecutor> pools = new EnumMap<>(ResourceClass.class);

    public JobDispatcher(StepClaimer claimer, StepExecutor executor, KidsKlubProperties properties) {
        this.claimer = claimer;
        this.executor = executor;
        this.properties = properties;
        for (ResourceClass resourceClass : ResourceClass.values()) {
            int permits = permits(resourceClass);
            semaphores.put(resourceClass, new Semaphore(permits));
            ThreadPoolTaskExecutor pool = new ThreadPoolTaskExecutor();
            pool.setCorePoolSize(permits);
            pool.setMaxPoolSize(permits);
            pool.setQueueCapacity(0);
            pool.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
            pool.setThreadNamePrefix("job-" + resourceClass.name().toLowerCase() + "-");
            pool.initialize();
            pools.put(resourceClass, pool);
        }
    }

    @Scheduled(fixedDelayString = "${kidsklub.worker.poll-interval}")
    public void poll() {
        dispatchOnce();
    }

    @EventListener
    public void onStepFinished(StepFinishedEvent ignored) {
        dispatchOnce();
    }

    private void dispatchOnce() {
        for (ResourceClass resourceClass : ResourceClass.values()) {
            Semaphore semaphore = semaphores.get(resourceClass);
            ThreadPoolTaskExecutor pool = pools.get(resourceClass);
            while (semaphore.tryAcquire()) {
                var claimed = claimer.tryClaim(resourceClass);
                if (claimed.isEmpty()) {
                    semaphore.release();
                    break;
                }
                try {
                    pool.execute(() -> executor.submit(claimed.get(), semaphore::release));
                } catch (RuntimeException ex) {
                    semaphore.release();
                    break;
                }
            }
        }
    }

    private int permits(ResourceClass resourceClass) {
        return switch (resourceClass) {
            case LIGHT -> properties.worker().permits().light();
            case HEAVY -> properties.worker().permits().heavy();
            case IO -> properties.worker().permits().io();
        };
    }

    @PreDestroy
    void shutdown() {
        pools.values().forEach(ThreadPoolTaskExecutor::shutdown);
    }
}