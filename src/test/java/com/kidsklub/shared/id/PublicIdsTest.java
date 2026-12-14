package com.kidsklub.shared.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PublicIdsTest {

    @Test
    void newUuidProducesValidVersion7Uuids() {
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            UUID id = PublicIds.newUuid();
            assertThat(id.version()).isEqualTo(7);
            assertThat(seen.add(id)).isTrue();
            assertThat(PublicIds.isValidUuidString(id.toString())).isTrue();
        }
    }
}