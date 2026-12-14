package com.kidsklub.artwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kidsklub.spike.artwork.DrawingPlanStrokeSupport;
import org.junit.jupiter.api.Test;

class DrawingPlanStrokeSupportTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void coercesEllipseRadiiFromR() {
        ObjectNode stroke = mapper.createObjectNode();
        stroke.put("id", "e1");
        stroke.put("kind", "ELLIPSE");
        stroke.put("strokeWidth", 2);
        stroke.put("stroke", "outline");
        stroke.put("fill", "body");
        stroke.put("fillOrder", 1);
        stroke.put("cx", 500);
        stroke.put("cy", 500);
        stroke.put("r", 180);
        stroke.put("rx", 0);
        stroke.put("ry", 0);

        ObjectNode out = DrawingPlanStrokeSupport.withAllFields(stroke, mapper);
        assertThat(out.path("rx").asDouble()).isEqualTo(180);
        assertThat(out.path("ry").asDouble()).isEqualTo(180);
    }

    @Test
    void coercesPartAnchorFromCenter() {
        ObjectNode stroke = mapper.createObjectNode();
        stroke.put("id", "p1");
        stroke.put("kind", "PART");
        stroke.put("strokeWidth", 4);
        stroke.put("stroke", "outline");
        stroke.put("fill", "none");
        stroke.put("fillOrder", 1);
        stroke.put("part", "eyes.round.happy");
        stroke.put("cx", 500);
        stroke.put("cy", 300);
        stroke.put("scale", 1.5);

        ObjectNode out = DrawingPlanStrokeSupport.withAllFields(stroke, mapper);
        assertThat(out.path("x").asDouble()).isEqualTo(500);
        assertThat(out.path("y").asDouble()).isEqualTo(300);
    }
}