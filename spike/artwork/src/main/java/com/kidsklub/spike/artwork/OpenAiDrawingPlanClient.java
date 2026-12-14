package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

public final class OpenAiDrawingPlanClient {

    private static final int DEFAULT_TIMEOUT_SECONDS = 600;
    private static final int MAX_ATTEMPTS = 2;

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;
    private final JsonNode schemaNode;
    private final Duration requestTimeout;

    public record Usage(int promptTokens, int completionTokens, int totalTokens, double estimatedUsd) {}

    public OpenAiDrawingPlanClient(ObjectMapper mapper, String apiKey, String model, Path schemaPath)
            throws IOException {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(60)).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        this.requestTimeout = requestTimeoutFromEnv();
        JsonNode loaded = mapper.readTree(schemaPath.toFile());
        this.schemaNode = forOpenAiStrict(loaded);
    }

    static Duration requestTimeoutFromEnv() {
        String raw = System.getenv("SPIKE_OPENAI_TIMEOUT_SECONDS");
        if (raw == null || raw.isBlank()) {
            return Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS);
        }
        try {
            int sec = Integer.parseInt(raw.trim());
            return Duration.ofSeconds(Math.clamp(sec, 60, 3600));
        } catch (NumberFormatException e) {
            return Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS);
        }
    }

    /** OpenAI strict mode rejects $schema/$id and requires all properties to be required (see oneOf stroke defs). */
    static JsonNode forOpenAiStrict(JsonNode schema) {
        if (schema instanceof ObjectNode object) {
            ObjectNode copy = object.deepCopy();
            copy.remove("$schema");
            copy.remove("$id");
            return copy;
        }
        return schema;
    }

    public record PlanResponse(String jsonPlan, Usage usage) {}

    public PlanResponse generate(String systemPrompt, String userPrompt) throws IOException, InterruptedException {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("temperature", 0.7);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        messages.addObject().put("role", "user").put("content", userPrompt);
        ObjectNode responseFormat = body.putObject("response_format");
        responseFormat.put("type", "json_schema");
        ObjectNode jsonSchema = responseFormat.putObject("json_schema");
        jsonSchema.put("name", "drawing_plan");
        jsonSchema.put("strict", true);
        jsonSchema.set("schema", schemaNode);

        IOException lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return sendOnce(body, attempt);
            } catch (java.net.http.HttpTimeoutException e) {
                lastError = new IOException(
                        "OpenAI request timed out after " + requestTimeout.toSeconds() + "s (attempt " + attempt
                                + "/" + MAX_ATTEMPTS + ")",
                        e);
                if (attempt < MAX_ATTEMPTS) {
                    System.err.println(lastError.getMessage() + " — retrying…");
                }
            }
        }
        throw lastError;
    }

    private PlanResponse sendOnce(ObjectNode body, int attempt) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .timeout(requestTimeout)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response =
                http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 400) {
            throw new IOException("OpenAI HTTP " + response.statusCode() + ": " + response.body());
        }
        JsonNode root = mapper.readTree(response.body());
        String content = root.path("choices").path(0).path("message").path("content").asText();
        JsonNode usageNode = root.path("usage");
        int prompt = usageNode.path("prompt_tokens").asInt();
        int completion = usageNode.path("completion_tokens").asInt();
        int total = usageNode.path("total_tokens").asInt();
        double usd = estimateUsd(prompt, completion, model);
        if (attempt > 1) {
            System.out.println("  OpenAI succeeded on attempt " + attempt);
        }
        return new PlanResponse(content, new Usage(prompt, completion, total, usd));
    }

    static double estimateUsd(int promptTokens, int completionTokens, String model) {
        double inPerM = model.startsWith("gpt-4o") ? 2.5 : 0.15;
        double outPerM = model.startsWith("gpt-4o") ? 10.0 : 0.6;
        return (promptTokens * inPerM + completionTokens * outPerM) / 1_000_000.0;
    }

    /** Compact system prompt for API calls (rules + part list; excludes few-shot examples). */
    public static String loadPromptTemplate(Path promptMd) throws IOException {
        String text = Files.readString(promptMd);
        int fewShot = text.indexOf("## Few-shot");
        String system = fewShot > 0 ? text.substring(0, fewShot) : text;
        return system.trim();
    }

    public static String userFromTemplate(Path promptMd, String title, String stageKeysPipe) throws IOException {
        return userFromTemplate(title, stageKeysPipe, null);
    }

    public static String userFromTemplate(String title, String stageKeysPipe, String validationFeedback) {
        int stageCount = stageKeysPipe.split("\\|", -1).length;
        StringBuilder sb = new StringBuilder();
        sb.append(
                """
                Generate one DrawingPlan JSON for topic: %s
                You MUST include exactly %d stages with keys in this exact order: %s
                Each stage's strokes array must include ALL strokes from previous stages (cumulative), plus new strokes.
                Use uppercase kind values: PATH, CIRCLE, ELLIPSE, RECT, POLYGON, PART.
                ELLIPSE: set rx and ry (not r). PART: use x,y for position. Legs = RECT primitives, not invented PART ids.
                Every stroke needs strokeWidth >= 1, fill, fillOrder, and all geometry fields (use sentinels from the system prompt).
                Final stage must have at least 5 strokes total.
                """
                        .formatted(title, stageCount, stageKeysPipe));
        if (validationFeedback != null && !validationFeedback.isBlank()) {
            sb.append("\nThe previous attempt failed validation. Fix these issues:\n")
                    .append(validationFeedback)
                    .append('\n');
        }
        sb.append("Return JSON only.");
        return sb.toString();
    }

    public static String augmentSystemPrompt(String compactPrompt, String allowedPartIdsCsv) {
        return compactPrompt
                + "\n\n## Allowed PART ids (exhaustive; never use any other part string)\n\n`"
                + allowedPartIdsCsv
                + "`\n";
    }

    public static Optional<String> apiKeyFromEnv() {
        String key = System.getenv("OPENAI_API_KEY");
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(key.trim());
    }
}