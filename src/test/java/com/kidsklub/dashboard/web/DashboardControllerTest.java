package com.kidsklub.dashboard.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.kidsklub.dashboard.service.DashboardService;
import com.kidsklub.shared.config.KidsKlubProperties;
import java.util.List;
import java.util.Map;
import com.kidsklub.catalog.api.DashboardTopicStatsDto;
import com.kidsklub.catalog.domain.TopicStatus;
import org.junit.jupiter.api.Test;
import com.admintheme.nimbus.nav.NavigationRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = DashboardController.class)
@AutoConfigureMockMvc(addFilters = false)
@EnableConfigurationProperties(KidsKlubProperties.class)
@ActiveProfiles("test")
@TestPropertySource(
        properties = {
            "kidsklub.node.roles=web",
            "kidsklub.brand.name=Kids Klub Studio",
            "kidsklub.brand.channel-brand=DoodleKlub",
            "kidsklub.worker.poll-interval=5s",
            "kidsklub.worker.lease-duration=2m",
            "kidsklub.worker.permits.light=4",
            "kidsklub.worker.permits.heavy=1",
            "kidsklub.worker.permits.io=1",
            "kidsklub.worker.min-free-disk=10GB",
            "kidsklub.worker.scratch-dir=./scratch",
            "kidsklub.retention.superseded-days=30",
            "kidsklub.retention.failed-scratch-days=3",
            "kidsklub.retention.job-days=180",
            "kidsklub.encryption.active-key=k-test",
            "kidsklub.encryption.keys=k-test:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        })
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NavigationRegistry navigationRegistry;

    @MockBean
    private DashboardService dashboardService;

    @Test
    void dashboardRendersShell() throws Exception {
        org.mockito.Mockito.when(dashboardService.snapshot())
                .thenReturn(
                        new DashboardService.DashboardSnapshot(
                                new DashboardTopicStatsDto(
                                        0,
                                        java.util.Arrays.stream(TopicStatus.values())
                                                .collect(
                                                        java.util.stream.Collectors.toMap(
                                                                s -> s, s -> 0L))),
                                0,
                                0,
                                List.of()));
        mockMvc
                .perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard/index"));
    }
}