package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Locale;

/** OpenAI strict schema requires every stroke field; unused values are sentinels. */
public final class DrawingPlanStrokeSupport {

    private DrawingPlanStrokeSupport() {}

    public static final double SENTINEL_NUM = 0;
    public static final String SENTINEL_STR = "";

    public static JsonNode normalizePlan(JsonNode plan, ObjectMapper mapper) {
        if (!(plan instanceof ObjectNode root)) {
            return plan;
        }
        JsonNode stages = root.get("stages");
        if (stages == null || !stages.isArray()) {
            return plan;
        }
        for (JsonNode stage : stages) {
            if (stage instanceof ObjectNode stageObj) {
                JsonNode strokes = stageObj.get("strokes");
                if (strokes instanceof ArrayNode arr) {
                    for (int i = 0; i < arr.size(); i++) {
                        JsonNode s = arr.get(i);
                        if (s instanceof ObjectNode strokeObj) {
                            arr.set(i, withAllFields(strokeObj, mapper));
                        }
                    }
                }
            }
        }
        return root;
    }

    private static final double DEFAULT_STROKE_WIDTH = 8;

    public static ObjectNode withAllFields(ObjectNode stroke, ObjectMapper mapper) {
        ObjectNode out = stroke.deepCopy();
        if (out.has("kind")) {
            out.put("kind", out.path("kind").asText("").toUpperCase(Locale.ROOT));
        }
        double strokeWidth = out.path("strokeWidth").asDouble(0);
        if (strokeWidth < 1) {
            out.put("strokeWidth", DEFAULT_STROKE_WIDTH);
        }
        putDefault(out, "d", SENTINEL_STR);
        putDefault(out, "cx", SENTINEL_NUM);
        putDefault(out, "cy", SENTINEL_NUM);
        putDefault(out, "r", SENTINEL_NUM);
        putDefault(out, "rx", SENTINEL_NUM);
        putDefault(out, "ry", SENTINEL_NUM);
        putDefault(out, "x", SENTINEL_NUM);
        putDefault(out, "y", SENTINEL_NUM);
        putDefault(out, "width", SENTINEL_NUM);
        putDefault(out, "height", SENTINEL_NUM);
        putDefault(out, "points", SENTINEL_STR);
        putDefault(out, "part", SENTINEL_STR);
        if (!out.has("scale")) {
            out.put("scale", 1.0);
        }
        if (!out.has("fill")) {
            out.put("fill", "none");
        }
        if (!out.has("fillOrder")) {
            out.put("fillOrder", 1);
        }
        coerceGeometry(out);
        return out;
    }

    /** Repair common LLM mistakes (ellipse radii in {@code r}, PART anchor in {@code cx}/{@code cy}). */
    static void coerceGeometry(ObjectNode out) {
        String kind = out.path("kind").asText("").toUpperCase(Locale.ROOT);
        double r = out.path("r").asDouble(0);
        double rx = out.path("rx").asDouble(0);
        double ry = out.path("ry").asDouble(0);
        switch (kind) {
            case "ELLIPSE" -> {
                if (rx < 1 && r >= 1) {
                    rx = r;
                }
                if (ry < 1 && r >= 1) {
                    ry = r;
                }
                if (ry < 1 && rx >= 1) {
                    ry = rx;
                }
                if (rx < 1 && ry >= 1) {
                    rx = ry;
                }
                out.put("rx", rx);
                out.put("ry", ry);
            }
            case "CIRCLE" -> {
                if (r < 1 && rx >= 1) {
                    out.put("r", rx);
                } else if (r < 1 && ry >= 1) {
                    out.put("r", ry);
                }
            }
            case "PART" -> {
                double x = out.path("x").asDouble(0);
                double y = out.path("y").asDouble(0);
                double cx = out.path("cx").asDouble(0);
                double cy = out.path("cy").asDouble(0);
                if (x == 0 && y == 0 && (cx != 0 || cy != 0)) {
                    out.put("x", cx);
                    out.put("y", cy);
                }
            }
            default -> {}
        }
    }

    public static ObjectNode slimForDomain(ObjectNode stroke, ObjectMapper mapper) {
        String kind = stroke.path("kind").asText("").toUpperCase(Locale.ROOT);
        ObjectNode out = mapper.createObjectNode();
        copy(stroke, out, "id", "strokeWidth", "stroke", "fill", "fillOrder");
        out.put("kind", kind);
        switch (kind) {
            case "PATH" -> copy(stroke, out, "d");
            case "CIRCLE" -> copy(stroke, out, "cx", "cy", "r");
            case "ELLIPSE" -> copy(stroke, out, "cx", "cy", "rx", "ry");
            case "RECT" -> copy(stroke, out, "x", "y", "width", "height", "rx", "ry");
            case "POLYGON" -> copy(stroke, out, "points");
            case "PART" -> copy(stroke, out, "part", "x", "y", "scale");
            default -> {}
        }
        return out;
    }

    public static JsonNode slimPlanForDomain(JsonNode plan, ObjectMapper mapper) {
        ObjectNode copy = plan.deepCopy();
        JsonNode stages = copy.get("stages");
        if (stages instanceof ArrayNode stageArr) {
            for (int s = 0; s < stageArr.size(); s++) {
                JsonNode stage = stageArr.get(s);
                if (stage instanceof ObjectNode stageObj) {
                    JsonNode strokes = stageObj.get("strokes");
                    if (strokes instanceof ArrayNode strokeArr) {
                        for (int i = 0; i < strokeArr.size(); i++) {
                            JsonNode st = strokeArr.get(i);
                            if (st instanceof ObjectNode strokeObj) {
                                strokeArr.set(i, slimForDomain(strokeObj, mapper));
                            }
                        }
                    }
                }
            }
        }
        return copy;
    }

    private static void putDefault(ObjectNode node, String field, String value) {
        if (!node.has(field)) {
            node.put(field, value);
        }
    }

    private static void putDefault(ObjectNode node, String field, double value) {
        if (!node.has(field)) {
            node.put(field, value);
        }
    }

    private static void copy(JsonNode from, ObjectNode to, String... fields) {
        for (String f : fields) {
            if (from.has(f)) {
                to.set(f, from.get(f));
            }
        }
    }
}