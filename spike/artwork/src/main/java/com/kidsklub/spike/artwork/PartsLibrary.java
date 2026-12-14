package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
public final class PartsLibrary {

    private final Map<String, JsonNode> parts;
    private final double localWidth;
    private final double localHeight;

  private PartsLibrary(Map<String, JsonNode> parts, double localWidth, double localHeight) {
        this.parts = parts;
        this.localWidth = localWidth;
        this.localHeight = localHeight;
    }

    public static PartsLibrary load(Path partsJson, ObjectMapper mapper) throws IOException {
        JsonNode root = mapper.readTree(partsJson.toFile());
        double w = root.path("localBox").path("width").asDouble(100);
        double h = root.path("localBox").path("height").asDouble(100);
        Map<String, JsonNode> map = new HashMap<>();
        JsonNode partsNode = root.get("parts");
        if (partsNode != null && partsNode.isObject()) {
            partsNode.fields()
                    .forEachRemaining(e -> map.put(e.getKey(), e.getValue().get("strokes")));
        }
        return new PartsLibrary(Collections.unmodifiableMap(map), w, h);
    }

    public Set<String> partIds() {
        return parts.keySet();
    }

    public JsonNode strokesForPart(String partId) {
        return parts.get(partId);
    }

    public double localWidth() {
        return localWidth;
    }

    public double localHeight() {
        return localHeight;
    }
}