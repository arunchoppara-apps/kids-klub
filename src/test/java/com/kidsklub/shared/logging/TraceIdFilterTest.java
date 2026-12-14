package com.kidsklub.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@WebMvcTest(excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({TraceIdFilterTest.TestConfig.class, TraceIdFilter.class})
@AutoConfigureMockMvc(addFilters = true)
class TraceIdFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void setsAndClearsMdcAndEchoesHeader() throws Exception {
        assertThat(MDC.get(TraceIdFilter.TRACE_ID_KEY)).isNull();
        mockMvc.perform(get("/trace-test").header(TraceIdFilter.REQUEST_ID_HEADER, "abc-123"))
                .andExpect(status().isOk())
                .andExpect(header().string(TraceIdFilter.REQUEST_ID_HEADER, "abc-123"));
        assertThat(MDC.get(TraceIdFilter.TRACE_ID_KEY)).isNull();
    }

    @Configuration
    @EnableWebMvc
    static class TestConfig {

        @Bean
        TracePingController tracePingController() {
            return new TracePingController();
        }
    }

    @Controller
    static class TracePingController {

        @GetMapping("/trace-test")
        @ResponseBody
        String ping() {
            return MDC.get(TraceIdFilter.TRACE_ID_KEY);
        }
    }
}