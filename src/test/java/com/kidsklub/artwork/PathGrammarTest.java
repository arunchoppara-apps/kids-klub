package com.kidsklub.artwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.spike.artwork.PathGrammar;
import org.junit.jupiter.api.Test;

class PathGrammarTest {

    @Test
    void acceptsSimpleQuadratic() {
        var r = PathGrammar.validate("M 30 62 Q 50 82 70 62");
        assertThat(r.valid()).isTrue();
        assertThat(r.segmentCount()).isEqualTo(1);
    }

    @Test
    void rejectsDisallowedCommand() {
        var r = PathGrammar.validate("M 0 0 H 50");
        assertThat(r.valid()).isFalse();
    }

    @Test
    void rejectsTooManySegments() {
        var r = PathGrammar.validate("M 0 0 L 10 10 L 20 20 L 30 30 L 40 40 L 50 50 L 60 60 L 70 70");
        assertThat(r.valid()).isFalse();
    }
}