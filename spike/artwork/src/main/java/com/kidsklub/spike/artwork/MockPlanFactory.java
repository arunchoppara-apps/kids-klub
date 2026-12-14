package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Deterministic plans for CI / dry-run without OpenAI. Not used for go/no-go scoring. */
public final class MockPlanFactory {

    private MockPlanFactory() {}

    public static List<String> candidatesForTopic(
            String topicId, String title, List<String> stageKeys, int variants, ObjectMapper mapper)
            throws IOException {
        List<String> jsonPlans = new ArrayList<>();
        for (int v = 0; v < variants; v++) {
            jsonPlans.add(mapper.writeValueAsString(buildPlan(topicId, title, stageKeys, v, mapper)));
        }
        return jsonPlans;
    }

    private static ObjectNode buildPlan(
            String topicId, String title, List<String> stageKeys, int variant, ObjectMapper mapper)
            throws IOException {
        if ("elephant".equals(topicId)) {
            Path fixture = SpikePaths.artworkRoot().resolve("fixtures/elephant-plan.json");
            return (ObjectNode) mapper.readTree(fixture.toFile());
        }
        ObjectNode root = mapper.createObjectNode();
        root.putObject("canvas").put("width", 1000).put("height", 1000);
        root.put("style", "SIMPLE_CARTOON");
        root.put("background", "#FFFDF7");
        ArrayNode palette = root.putArray("palette");
        palette.addObject().put("id", "main").put("hex", shade(variant, "#81D4FA"));
        palette.addObject().put("id", "accent").put("hex", shade(variant, "#F48FB1"));
        palette.addObject().put("id", "outline").put("hex", "#263238");
        palette.addObject().put("id", "eye-white").put("hex", "#FFFFFF");
        palette.addObject().put("id", "eye-pupil").put("hex", "#212121");

        ArrayNode stages = root.putArray("stages");
        List<ObjectNode> cumulative = new ArrayList<>();
        for (int i = 0; i < stageKeys.size(); i++) {
            String key = stageKeys.get(i);
            ObjectNode stroke = baseStrokeForStage(key, i, variant, mapper);
            cumulative.add(stroke);
            ObjectNode stage = stages.addObject();
            stage.put("key", key);
            stage.put("title", "Step: " + title + " — " + key);
            ArrayNode strokes = stage.putArray("strokes");
            cumulative.forEach(s -> strokes.add(s.deepCopy()));
            if ("face".equals(key) || key.contains("face")) {
                ObjectNode eyes = mapper.createObjectNode();
                eyes.put("id", "face-part");
                eyes.put("kind", "PART");
                eyes.put("part", "eyes.round.happy");
                eyes.put("x", 500);
                eyes.put("y", 380);
                eyes.put("scale", 1.5);
                eyes.put("strokeWidth", 4);
                eyes.put("stroke", "outline");
                eyes.put("fill", "none");
                eyes.put("fillOrder", 50);
                strokes.add(eyes);
            }
            if (i == stageKeys.size() - 1) {
                padStrokesToMinimum(strokes, mapper, 5);
            }
        }
        return root;
    }

    private static void padStrokesToMinimum(ArrayNode strokes, ObjectMapper mapper, int min) {
        int n = 0;
        while (strokes.size() < min) {
            ObjectNode dot = mapper.createObjectNode();
            dot.put("id", "detail-" + n);
            dot.put("kind", "CIRCLE");
            dot.put("cx", 420 + n * 40);
            dot.put("cy", 700);
            dot.put("r", 12);
            dot.put("strokeWidth", 4);
            dot.put("stroke", "outline");
            dot.put("fill", "accent");
            dot.put("fillOrder", 90 + n);
            strokes.add(dot);
            n++;
        }
    }

    private static ObjectNode baseStrokeForStage(String key, int index, int variant, ObjectMapper mapper) {
        ObjectNode stroke = mapper.createObjectNode();
        stroke.put("id", "shape-" + key);
        stroke.put("kind", "ELLIPSE");
        stroke.put("cx", 500);
        stroke.put("cy", 520 - index * 15);
        stroke.put("rx", 180 - index * 8 + variant * 5);
        stroke.put("ry", 140 - index * 6);
        stroke.put("strokeWidth", 8);
        stroke.put("stroke", "outline");
        stroke.put("fill", "main");
        stroke.put("fillOrder", 1 + index);
        return stroke;
    }

    private static String shade(int variant, String hex) {
        int offset = variant * 0x050505;
        int rgb = Integer.parseInt(hex.substring(1), 16);
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + ((offset >> 16) & 0xFF));
        int g = Math.min(255, ((rgb >> 8) & 0xFF) + ((offset >> 8) & 0xFF));
        int b = Math.min(255, (rgb & 0xFF) + (offset & 0xFF));
        return String.format("#%06X", (r << 16) | (g << 8) | b);
    }
}