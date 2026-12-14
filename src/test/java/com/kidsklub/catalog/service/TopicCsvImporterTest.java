package com.kidsklub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TopicCsvImporterTest {

    @Test
    void parsesSimpleCsvLine() {
        List<String> cells = TopicCsvImporter.parseCsvLine("title,slug,EASY,AGE_3_5,k1;k2");
        assertThat(cells).containsExactly("title", "slug", "EASY", "AGE_3_5", "k1;k2");
    }

    @Test
    void parsesQuotedCommas() {
        List<String> cells = TopicCsvImporter.parseCsvLine("\"Hello, world\",animals,EASY,AGE_3_5,");
        assertThat(cells.get(0)).isEqualTo("Hello, world");
    }
}