package com.kidsklub.integration.job;

import com.kidsklub.job.api.JobStepHandler;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class JobEngineTestConfig {

    @Bean
    TestScriptHandler testScriptHandler() {
        return new TestScriptHandler();
    }

    @Bean
    @Primary
    JobStepHandler scriptGenerationTestHandler(TestScriptHandler handler) {
        return handler;
    }
}