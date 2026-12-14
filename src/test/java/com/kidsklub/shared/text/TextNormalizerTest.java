package com.kidsklub.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextNormalizerTest {

    @Test
    void normalisesDrawTutorialTitle() {
        assertThat(TextNormalizer.topicKey("How to Draw a Cute Elephant!")).isEqualTo("cute elephant");
    }

    @Test
    void singularisesTrailingPlural() {
        assertThat(TextNormalizer.topicKey("red elephants")).isEqualTo("red elephant");
    }

    @Test
    void keywordStripsPunctuation() {
        assertThat(TextNormalizer.keyword("  Fun-Time!! ")).isEqualTo("fun time");
    }
}