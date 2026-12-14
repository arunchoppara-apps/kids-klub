package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PlanValidatorLite {

    private final JsonSchema jsonSchema;
    private final PartsLibrary parts;
    private final ObjectMapper mapper;

    public PlanValidatorLite(Path schemaPath, PartsLibrary parts, ObjectMapper mapper) throws IOException {
        JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
        this.jsonSchema = factory.getSchema(mapper.readTree(schemaPath.toFile()));
        this.parts = parts;
        this.mapper = mapper;
    }

    public record ValidationResult(boolean valid, List<String> errors, List<String> warnings) {}

    public ValidationResult validate(JsonNode plan, List<String> expectedStageKeys) {
        JsonNode normalized = DrawingPlanStrokeSupport.normalizePlan(plan, mapper);
        Set<ValidationMessage> schemaErrors = jsonSchema.validate(normalized);
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (ValidationMessage msg : schemaErrors) {
            errors.add("schema: " + msg.getMessage());
        }

        JsonNode stages = normalized.get("stages");
        if (stages == null || !stages.isArray()) {
            return new ValidationResult(false, errors, warnings);
        }

        List<String> keysFound = new ArrayList<>();
        stages.forEach(s -> keysFound.add(s.path("key").asText()));
        if (expectedStageKeys != null && !expectedStageKeys.isEmpty()) {
            if (!keysFound.equals(expectedStageKeys)) {
                errors.add("stage keys mismatch: expected " + expectedStageKeys + " but got " + keysFound);
            }
        }

        int strokeCount = 0;
        JsonNode lastStage = stages.get(stages.size() - 1);
        if (lastStage != null && lastStage.has("strokes")) {
            strokeCount = lastStage.get("strokes").size();
        }
        if (strokeCount < 5 || strokeCount > 60) {
            errors.add("stroke count in final stage: " + strokeCount + " (required 5–60)");
        }

        for (JsonNode stage : stages) {
            JsonNode strokes = stage.get("strokes");
            if (strokes == null) {
                continue;
            }
            Set<String> idsInStage = new HashSet<>();
            for (JsonNode stroke : strokes) {
                String id = stroke.path("id").asText();
                if (!idsInStage.add(id)) {
                    errors.add("duplicate stroke id in stage " + stage.path("key").asText() + ": " + id);
                }
                validateStroke(stroke, errors, warnings);
            }
        }

        return new ValidationResult(errors.isEmpty(), errors, warnings);
    }

    private void validateStroke(JsonNode stroke, List<String> errors, List<String> warnings) {
        String kind = stroke.path("kind").asText().toUpperCase(Locale.ROOT);
        if (stroke.path("strokeWidth").asDouble(0) < 1) {
            errors.add(stroke.path("id").asText() + ": strokeWidth must be >= 1");
        }
        switch (kind) {
            case "PATH" -> {
                String d = stroke.path("d").asText(null);
                if (d == null || d.isBlank()) {
                    errors.add(stroke.path("id").asText() + ": PATH requires non-empty d");
                    break;
                }
                PathGrammar.Result pr = PathGrammar.validate(d);
                if (!pr.valid()) {
                    pr.errors().forEach(e -> errors.add(stroke.path("id").asText() + ": " + e));
                } else if (pr.segmentCount() >= 7) {
                    warnings.add(stroke.path("id").asText() + ": PATH has " + pr.segmentCount() + " segments");
                }
            }
            case "PART" -> {
                String part = stroke.path("part").asText();
                if (part == null || part.isBlank()) {
                    errors.add(stroke.path("id").asText() + ": PART requires part id");
                    break;
                }
                if (!parts.partIds().contains(part)) {
                    errors.add("unknown part: " + part);
                }
                if (!stroke.has("x") || !stroke.has("y")) {
                    errors.add("PART " + stroke.path("id").asText() + " requires x and y");
                }
            }
            case "CIRCLE" -> {
                require(stroke, errors, "cx", "cy", "r");
                if (stroke.path("r").asDouble(0) < 1) {
                    errors.add(stroke.path("id").asText() + ": CIRCLE r must be >= 1");
                }
            }
            case "ELLIPSE" -> {
                require(stroke, errors, "cx", "cy", "rx", "ry");
                if (stroke.path("rx").asDouble(0) < 1 || stroke.path("ry").asDouble(0) < 1) {
                    errors.add(stroke.path("id").asText() + ": ELLIPSE rx and ry must be >= 1");
                }
            }
            case "RECT" -> require(stroke, errors, "x", "y", "width", "height", "rx", "ry");
            case "POLYGON" -> {
                if (!stroke.has("points")) {
                    errors.add("POLYGON missing points");
                }
            }
            default -> errors.add("unknown kind: " + kind);
        }
        checkBounds(stroke, kind, errors);
    }

    private static void require(JsonNode stroke, List<String> errors, String... fields) {
        for (String f : fields) {
            if (!stroke.has(f)) {
                errors.add(stroke.path("id").asText() + " missing " + f);
            }
        }
    }

    private static void checkBounds(JsonNode stroke, String kind, List<String> errors) {
        double margin = 80;
        double max = 1000 + margin;
        double min = -margin;
        switch (kind) {
            case "CIRCLE" -> {
                double cx = stroke.path("cx").asDouble();
                double cy = stroke.path("cy").asDouble();
                double r = stroke.path("r").asDouble();
                if (out(cx - r, cy - r, cx + r, cy + r, min, max)) {
                    errors.add(stroke.path("id").asText() + " out of canvas bounds");
                }
            }
            case "ELLIPSE" -> {
                double cx = stroke.path("cx").asDouble();
                double cy = stroke.path("cy").asDouble();
                double rx = stroke.path("rx").asDouble();
                double ry = stroke.path("ry").asDouble();
                if (out(cx - rx, cy - ry, cx + rx, cy + ry, min, max)) {
                    errors.add(stroke.path("id").asText() + " out of canvas bounds");
                }
            }
            case "RECT" -> {
                double x = stroke.path("x").asDouble();
                double y = stroke.path("y").asDouble();
                double w = stroke.path("width").asDouble();
                double h = stroke.path("height").asDouble();
                if (out(x, y, x + w, y + h, min, max)) {
                    errors.add(stroke.path("id").asText() + " out of canvas bounds");
                }
            }
            default -> {}
        }
    }

    private static boolean out(double x0, double y0, double x1, double y1, double min, double max) {
        return x0 < min || y0 < min || x1 > max || y1 > max;
    }
}