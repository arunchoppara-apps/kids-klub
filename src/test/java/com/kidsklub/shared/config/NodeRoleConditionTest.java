package com.kidsklub.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.kidsklub.dashboard.web.DashboardController;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "kidsklub.node.roles=web")
class NodeRoleWebOnlyTest {

    @Autowired(required = false)
    private DashboardController homeController;

    @Autowired(required = false)
    private WorkerRoleMarker workerRoleMarker;

    @Test
    void enablesHomeOnly() {
        assertThat(homeController).isNotNull();
        assertThat(workerRoleMarker).isNull();
    }
}

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "kidsklub.node.roles=worker")
class NodeRoleWorkerOnlyTest {

    @Autowired(required = false)
    private DashboardController homeController;

    @Autowired(required = false)
    private WorkerRoleMarker workerRoleMarker;

    @Test
    void enablesWorkerOnly() {
        assertThat(homeController).isNull();
        assertThat(workerRoleMarker).isNotNull();
    }
}

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "kidsklub.node.roles=web,worker")
class NodeRoleBothTest {

    @Autowired(required = false)
    private DashboardController homeController;

    @Autowired(required = false)
    private WorkerRoleMarker workerRoleMarker;

    @Test
    void enablesBoth() {
        assertThat(homeController).isNotNull();
        assertThat(workerRoleMarker).isNotNull();
    }
}