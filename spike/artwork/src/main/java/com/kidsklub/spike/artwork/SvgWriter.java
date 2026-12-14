package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SvgWriter {

    private final PartsLibrary parts;

    public SvgWriter(PartsLibrary parts) {
        this.parts = parts;
    }

    public enum Mode {
        OUTLINE,
        COLOURED
    }

    public String renderStage(JsonNode plan, int stageIndex, Mode mode) {
        int w = plan.path("canvas").path("width").asInt(1000);
        int h = plan.path("canvas").path("height").asInt(1000);
        String bg = plan.path("background").asText("#FFFFFF");
        Map<String, String> palette = paletteMap(plan);

        JsonNode stages = plan.get("stages");
        JsonNode stage = stages.get(stageIndex);
        List<RenderOp> ops = new ArrayList<>();
        for (JsonNode stroke : stage.get("strokes")) {
            expandStroke(stroke, palette, mode, ops);
        }
        ops.sort(Comparator.comparingInt(RenderOp::fillOrder));

        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(w)
                .append(' ')
                .append(h)
                .append("\" width=\"")
                .append(w)
                .append("\" height=\"")
                .append(h)
                .append("\">");
        if (mode == Mode.COLOURED) {
            sb.append("<rect width=\"100%\" height=\"100%\" fill=\"")
                    .append(escapeAttr(resolveColor(bg, palette)))
                    .append("\"/>");
        } else {
            sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>");
        }
        for (RenderOp op : ops) {
            sb.append(op.svg());
        }
        sb.append("</svg>");
        return sb.toString();
    }

    public static String escapeAttr(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private void expandStroke(JsonNode stroke, Map<String, String> palette, Mode mode, List<RenderOp> ops) {
        String kind = stroke.path("kind").asText().toUpperCase(Locale.ROOT);
        if ("PART".equals(kind)) {
            String partId = stroke.path("part").asText();
            JsonNode partStrokes = parts.strokesForPart(partId);
            if (partStrokes == null) {
                return;
            }
            double x = stroke.path("x").asDouble(500);
            double y = stroke.path("y").asDouble(500);
            double scale = stroke.has("scale") ? stroke.path("scale").asDouble(1) : 1.0;
            double lw = parts.localWidth();
            double lh = parts.localHeight();
            double tx = x - (lw * scale) / 2;
            double ty = y - (lh * scale) / 2;
            String wrapOpen = "<g transform=\"translate(" + tx + "," + ty + ") scale(" + scale + ")\">";
            String wrapClose = "</g>";
            int baseOrder = stroke.path("fillOrder").asInt(50);
            int i = 0;
            for (JsonNode child : partStrokes) {
                JsonNode merged = child.deepCopy();
                if (stroke.has("stroke")) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) merged).put("stroke", stroke.path("stroke").asText());
                }
                if (stroke.has("strokeWidth")) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) merged)
                            .put("strokeWidth", stroke.path("strokeWidth").asDouble());
                }
                String fragment = strokeElement(merged, palette, mode);
                ops.add(new RenderOp(baseOrder + i, wrapOpen + fragment + wrapClose));
                i++;
            }
            return;
        }
        ops.add(new RenderOp(stroke.path("fillOrder").asInt(50), strokeElement(stroke, palette, mode)));
    }

    private String strokeElement(JsonNode stroke, Map<String, String> palette, Mode mode) {
        String kind = stroke.path("kind").asText().toUpperCase(Locale.ROOT);
        double sw = stroke.path("strokeWidth").asDouble(2);
        String strokeColor = resolveColor(stroke.path("stroke").asText("#263238"), palette);
        String fill = stroke.has("fill") ? stroke.path("fill").asText() : "none";
        String fillAttr = "none";
        if (mode == Mode.COLOURED && fill != null && !"none".equalsIgnoreCase(fill)) {
            fillAttr = resolveColor(fill, palette);
        }
        if (mode == Mode.OUTLINE) {
            fillAttr = "none";
        }
        return switch (kind) {
            case "PATH" -> "<path d=\"" + escapeAttr(stroke.path("d").asText()) + "\" fill=\"" + escapeAttr(fillAttr)
                    + "\" stroke=\"" + escapeAttr(strokeColor) + "\" stroke-width=\"" + sw
                    + "\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>";
            case "CIRCLE" -> "<circle cx=\"" + stroke.path("cx").asDouble() + "\" cy=\"" + stroke.path("cy").asDouble()
                    + "\" r=\"" + stroke.path("r").asDouble() + "\" fill=\"" + escapeAttr(fillAttr)
                    + "\" stroke=\"" + escapeAttr(strokeColor) + "\" stroke-width=\"" + sw + "\"/>";
            case "ELLIPSE" -> "<ellipse cx=\"" + stroke.path("cx").asDouble() + "\" cy=\""
                    + stroke.path("cy").asDouble() + "\" rx=\"" + stroke.path("rx").asDouble() + "\" ry=\""
                    + stroke.path("ry").asDouble() + "\" fill=\"" + escapeAttr(fillAttr) + "\" stroke=\""
                    + escapeAttr(strokeColor) + "\" stroke-width=\"" + sw + "\"/>";
            case "RECT" -> {
                double crx = stroke.path("rx").asDouble(0);
                double cry = stroke.path("ry").asDouble(crx);
                String rxAttr = crx > 0 ? " rx=\"" + crx + "\" ry=\"" + cry + "\"" : "";
                yield "<rect x=\"" + stroke.path("x").asDouble() + "\" y=\"" + stroke.path("y").asDouble()
                        + "\" width=\"" + stroke.path("width").asDouble() + "\" height=\""
                        + stroke.path("height").asDouble() + "\"" + rxAttr + " fill=\"" + escapeAttr(fillAttr)
                        + "\" stroke=\"" + escapeAttr(strokeColor) + "\" stroke-width=\"" + sw + "\"/>";
            }
            case "POLYGON" -> "<polygon points=\"" + escapeAttr(stroke.path("points").asText()) + "\" fill=\""
                    + escapeAttr(fillAttr) + "\" stroke=\"" + escapeAttr(strokeColor) + "\" stroke-width=\"" + sw
                    + "\"/>";
            default -> "";
        };
    }

    private static Map<String, String> paletteMap(JsonNode plan) {
        Map<String, String> map = new HashMap<>();
        JsonNode palette = plan.get("palette");
        if (palette != null) {
            for (JsonNode entry : palette) {
                map.put(entry.path("id").asText(), entry.path("hex").asText());
            }
        }
        return map;
    }

    private static String resolveColor(String ref, Map<String, String> palette) {
        if (ref == null) {
            return "#000000";
        }
        if (ref.startsWith("#")) {
            return ref;
        }
        return palette.getOrDefault(ref, ref.startsWith("#") ? ref : "#263238");
    }

    private record RenderOp(int fillOrder, String svg) {}
}