package com.kidsklub.shared.config;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "kidsklub")
@Validated
public record KidsKlubProperties(
        @Valid NodeProperties node,
        @Valid BrandProperties brand,
        @Valid WorkerProperties worker,
        @Valid RetentionProperties retention,
        @Valid @DefaultValue PipelineProperties pipeline,
        @Valid @DefaultValue JobEngineProperties job) {

    /**
     * PLACEHOLDER(phase-06…11): production pipeline is truncated until real step handlers exist.
     */
    public record PipelineProperties(@NotNull @DefaultValue("SCRIPT_GENERATION") String untilStep) {}

    public record JobEngineProperties(
            @DefaultValue("30m") Duration defaultStepTimeout,
            @DefaultValue("5s") Duration retryBaseDelay,
            @DefaultValue("15m") Duration retryMaxDelay,
            @DefaultValue("24h") Duration maxDeferralAge) {}

    public record NodeProperties(@NotBlank @ValidNodeRoles String roles) {

        public Set<NodeRole> activeRoles() {
            return NodeRoles.parse(roles);
        }
    }

    public record BrandProperties(@NotBlank String name, @NotBlank String channelBrand) {}

    public record WorkerProperties(
            Duration pollInterval,
            Duration leaseDuration,
            @Valid WorkerPermits permits,
            String minFreeDisk,
            String scratchDir) {}

    public record WorkerPermits(@Positive int light, @Positive int heavy, @Positive int io) {}

    public record RetentionProperties(
            @Positive int supersededDays, @Positive int failedScratchDays, @Positive int jobDays) {}

    /**
     * Parses a comma-separated role list and rejects unknown tokens at bind/validation time.
     */
    public static final class NodeRoles {

        private NodeRoles() {}

        public static Set<NodeRole> parse(String raw) {
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("kidsklub.node.roles must not be empty");
            }
            List<String> tokens =
                    java.util.Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
            if (tokens.isEmpty()) {
                throw new IllegalArgumentException("kidsklub.node.roles must not be empty");
            }
            return tokens.stream().map(NodeRoles::toRole).collect(Collectors.toUnmodifiableSet());
        }

        private static NodeRole toRole(String token) {
            try {
                return NodeRole.valueOf(token.toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Unknown node role: " + token);
            }
        }
    }
}