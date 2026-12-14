package com.kidsklub.artwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.spike.artwork.SvgWriter;
import org.junit.jupiter.api.Test;

class SvgWriterTest {

    @Test
    void escapesXmlInAttributes() {
        assertThat(SvgWriter.escapeAttr("a&b\"c<d>'"))
                .isEqualTo("a&amp;b&quot;c&lt;d&gt;&#39;");
    }

    @Test
    void encodesStandaloneAmpersand() {
        assertThat(SvgWriter.escapeAttr("fish&chips")).isEqualTo("fish&amp;chips");
    }
}