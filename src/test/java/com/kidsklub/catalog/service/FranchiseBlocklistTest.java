package com.kidsklub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.catalog.config.ContentProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

class FranchiseBlocklistTest {

    @Test
    void matchesCaseInsensitiveWordBoundary() {
        ContentProperties props = new ContentProperties();
        props.setBlockedTerms(List.of("pokemon"));
        FranchiseBlocklist blocklist = new FranchiseBlocklist(props);
        assertThat(blocklist.isBlocked("Learn to draw Pikachu pokemon today")).isTrue();
        assertThat(blocklist.isBlocked("A cute oak tree")).isFalse();
    }

    @Test
    void rejectsBlockedTitle() {
        ContentProperties props = new ContentProperties();
        props.setBlockedTerms(List.of("mickey mouse"));
        FranchiseBlocklist blocklist = new FranchiseBlocklist(props);
        assertThatThrownBy(() -> blocklist.assertAllowed("Draw Mickey Mouse", null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}