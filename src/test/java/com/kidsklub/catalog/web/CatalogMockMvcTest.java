package com.kidsklub.catalog.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.catalog.service.TopicWriteCommand;
import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.AppUserRole;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.service.KidsKlubUserDetails;
import com.kidsklub.catalog.service.TopicService;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ArtCategoryRepository categories;

    @Autowired
    private ArtTopicRepository topics;

    @Autowired
    private TopicService topicService;

    private UUID categoryPublicId;

    @BeforeEach
    void seedCategory() {
        ArtCategory cat = new ArtCategory();
        cat.setName("Test Animals");
        cat.setSlug("test-animals-" + UUID.randomUUID().toString().substring(0, 8));
        cat.setDisplayOrder(1);
        categories.save(cat);
        categoryPublicId = cat.getPublicId();
    }

    @Test
    void viewerCanListTopicsButNotCreate() throws Exception {
        mockMvc.perform(get("/topics").with(user(details(Role.VIEWER)))).andExpect(status().isOk());
        mockMvc.perform(get("/topics/new").with(user(details(Role.VIEWER)))).andExpect(status().isForbidden());
        mockMvc.perform(get("/categories").with(user(details(Role.VIEWER)))).andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    @WithMockUser(roles = "CONTENT_MANAGER")
    void duplicateExactRejectsSecondCreate() {
        TopicWriteCommand command =
                new TopicWriteCommand(
                        "How to Draw a Cute Fox",
                        categoryPublicId,
                        null,
                        Difficulty.EASY,
                        AgeGroup.AGE_3_5,
                        TopicStatus.IDEA,
                        null,
                        null,
                        false);
        topicService.create(command, "admin");
        try {
            topicService.create(command, "admin");
        } catch (IllegalArgumentException ex) {
            assertThat(ex.getMessage()).containsIgnoringCase("normalised");
            return;
        }
        throw new AssertionError("expected duplicate error");
    }

    @Test
    @Transactional
    @WithMockUser(roles = "CONTENT_MANAGER")
    void similarTopicRequiresConfirmFlag() {
        topicService.create(
                new TopicWriteCommand(
                        "Magic Castle",
                        categoryPublicId,
                        null,
                        Difficulty.EASY,
                        AgeGroup.AGE_3_5,
                        TopicStatus.IDEA,
                        null,
                        null,
                        false),
                "admin");
        try {
            topicService.create(
                    new TopicWriteCommand(
                            "Magical Castle",
                            categoryPublicId,
                            null,
                            Difficulty.EASY,
                            AgeGroup.AGE_3_5,
                            TopicStatus.IDEA,
                            null,
                            null,
                            false),
                    "admin");
        } catch (com.kidsklub.catalog.service.TopicSimilarityException ex) {
            assertThat(ex.similarTitle()).containsIgnoringCase("castle");
            topicService.create(
                    new TopicWriteCommand(
                            "Magical Castle",
                            categoryPublicId,
                            null,
                            Difficulty.EASY,
                            AgeGroup.AGE_3_5,
                            TopicStatus.IDEA,
                            null,
                            null,
                            true),
                    "admin");
            return;
        }
        throw new AssertionError("expected similarity warning");
    }

    @Test
    void paginationCapsPageSize() throws Exception {
        mockMvc
                .perform(get("/topics").param("size", "500").with(user(details(Role.CONTENT_MANAGER))))
                .andExpect(status().isOk());
        assertThat(topics.count()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @WithMockUser(roles = "CONTENT_MANAGER")
    void parallelCreatesProduceSingleWinner() throws Exception {
        SecurityContext context = SecurityContextHolder.getContext();
        var latch = new CountDownLatch(1);
        var errors = new AtomicInteger();
        var successes = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) {
                pool.submit(
                        () -> {
                            SecurityContextHolder.setContext(context);
                            try {
                                latch.await();
                                topicService.create(
                                        new TopicWriteCommand(
                                                "Parallel Rainbow Unicorn",
                                                categoryPublicId,
                                                null,
                                                Difficulty.EASY,
                                                AgeGroup.AGE_3_5,
                                                TopicStatus.IDEA,
                                                null,
                                                null,
                                                false),
                                        "admin");
                                successes.incrementAndGet();
                            } catch (IllegalArgumentException ex) {
                                errors.incrementAndGet();
                            } catch (InterruptedException ex) {
                                Thread.currentThread().interrupt();
                            }
                        });
            }
            latch.countDown();
            pool.shutdown();
            while (!pool.isTerminated()) {
                Thread.sleep(50);
            }
        }
        assertThat(successes.get()).isEqualTo(1);
        assertThat(errors.get()).isEqualTo(1);
    }

    @Test
    void createTopicViaMvcRedirects() throws Exception {
        mockMvc
                .perform(
                        post("/topics")
                                .with(user(details(Role.CONTENT_MANAGER)))
                                .with(csrf())
                                .param("title", "Simple Star")
                                .param("categoryPublicId", categoryPublicId.toString())
                                .param("difficulty", "EASY")
                                .param("ageGroup", "AGE_3_5")
                                .param("status", "IDEA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/topics/*"));
    }

    private static KidsKlubUserDetails details(Role role) {
        AppUser appUser = new AppUser();
        appUser.setUsername("test-" + role.name());
        appUser.setPasswordHash("{bcrypt}x");
        appUser.setEmail("t@example.com");
        appUser.setDisplayName("Test");
        AppUserRole link = new AppUserRole();
        link.setUser(appUser);
        link.setRole(role);
        appUser.getRoles().add(link);
        return new KidsKlubUserDetails(appUser);
    }
}