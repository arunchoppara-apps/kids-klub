package com.kidsklub.spike.artwork;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Manual spike runner: {@code mvn -Pspike exec:java} or {@code -Dexec.args="--mock"}. */
public final class ArtworkSpikeMain {

    private static final int CANDIDATES_PER_TOPIC = 3;
    private static final int MAX_REPROMPT_ROUNDS = 2;
    private static final String DEFAULT_MODEL = "gpt-4o-mini";

    public static void main(String[] args) throws Exception {
        boolean mock = Arrays.stream(args).anyMatch(a -> "--mock".equalsIgnoreCase(a));
        Path root = SpikePaths.artworkRoot();
        Path out = SpikePaths.outputRoot();
        Files.createDirectories(out);
        Files.createDirectories(out.resolve("svg"));

        ObjectMapper mapper = new ObjectMapper();
        PartsLibrary parts = PartsLibrary.load(root.resolve("parts.json"), mapper);
        PlanValidatorLite validator = new PlanValidatorLite(
                root.resolve("drawing-plan.openai.schema.json"), parts, mapper);
        SvgWriter svgWriter = new SvgWriter(parts);

        List<TopicRecord> topics = readTopics(root.resolve("topics.csv"));
        Optional<String> onlyTopic = topicFilter(args);
        if (onlyTopic.isPresent()) {
            topics = topics.stream().filter(t -> t.id().equals(onlyTopic.get())).toList();
        }

        Optional<String> apiKey = OpenAiDrawingPlanClient.apiKeyFromEnv();
        boolean live = !mock && apiKey.isPresent();
        if (!mock && apiKey.isEmpty()) {
            System.out.println("OPENAI_API_KEY not set; running in --mock mode.");
            mock = true;
        }

        OpenAiDrawingPlanClient client = null;
        String systemPrompt = null;
        String model = System.getenv().getOrDefault("SPIKE_OPENAI_MODEL", DEFAULT_MODEL);
        if (live) {
            client = new OpenAiDrawingPlanClient(
                    mapper, apiKey.get(), model, root.resolve("drawing-plan.openai.schema.json"));
            String partCsv = String.join("`, `", parts.partIds());
            systemPrompt = OpenAiDrawingPlanClient.augmentSystemPrompt(
                    OpenAiDrawingPlanClient.loadPromptTemplate(root.resolve("prompt.md")), partCsv);
            System.out.println("Live OpenAI spike: model=" + model + ", timeout="
                    + OpenAiDrawingPlanClient.requestTimeoutFromEnv().toSeconds() + "s per request");
        }

        List<ContactSheetBuilder.CandidateView> views = new ArrayList<>();
        int validCount = 0;
        int total = 0;
        double cost = 0;

        for (TopicRecord topic : topics) {
            List<String> planJsons = new ArrayList<>();
            if (live) {
                String stageKeysPipe = String.join("|", topic.stageKeys());
                for (int c = 0; c < CANDIDATES_PER_TOPIC; c++) {
                    System.out.println("OpenAI: topic=" + topic.id() + " candidate " + (c + 1) + "/"
                            + CANDIDATES_PER_TOPIC + " …");
                    String feedback = null;
                    String acceptedJson = null;
                    for (int round = 0; round <= MAX_REPROMPT_ROUNDS; round++) {
                        if (round > 0) {
                            System.out.println("  re-prompt round " + round + "/" + MAX_REPROMPT_ROUNDS);
                        }
                        long started = System.currentTimeMillis();
                        String user = OpenAiDrawingPlanClient.userFromTemplate(
                                topic.title(), stageKeysPipe, feedback);
                        OpenAiDrawingPlanClient.PlanResponse resp = client.generate(systemPrompt, user);
                        long elapsedSec = (System.currentTimeMillis() - started) / 1000;
                        System.out.println("  finished in " + elapsedSec + "s; tokens=" + resp.usage().totalTokens()
                                + " (~$" + String.format("%.4f", resp.usage().estimatedUsd()) + ")");
                        cost += resp.usage().estimatedUsd();
                        acceptedJson = resp.jsonPlan();
                        JsonNode trial = DrawingPlanStrokeSupport.normalizePlan(
                                mapper.readTree(acceptedJson), mapper);
                        PlanValidatorLite.ValidationResult trialVr =
                                validator.validate(trial, topic.stageKeys());
                        if (trialVr.valid()) {
                            System.out.println("  validation OK"
                                    + (round > 0 ? " after re-prompt" : ""));
                            break;
                        }
                        if (round < MAX_REPROMPT_ROUNDS) {
                            feedback = formatFeedback(trialVr.errors(), 10);
                            System.out.println("  validation failed, will re-prompt: "
                                    + formatFeedback(trialVr.errors(), 3));
                        }
                    }
                    planJsons.add(acceptedJson);
                }
            } else {
                planJsons = MockPlanFactory.candidatesForTopic(
                        topic.id(), topic.title(), topic.stageKeys(), CANDIDATES_PER_TOPIC, mapper);
            }

            for (int c = 0; c < planJsons.size(); c++) {
                total++;
                JsonNode plan = mapper.readTree(planJsons.get(c));
                plan = DrawingPlanStrokeSupport.normalizePlan(plan, mapper);
                PlanValidatorLite.ValidationResult vr = validator.validate(plan, topic.stageKeys());
                boolean ok = vr.valid();
                if (ok) {
                    validCount++;
                } else {
                    List<String> err = vr.errors();
                    String summary = err.size() <= 8
                            ? err.toString()
                            : err.subList(0, 8) + " … (+" + (err.size() - 8) + " more)";
                    System.out.println("INVALID " + topic.id() + " #" + (c + 1) + ": " + summary);
                }

                if (live) {
                    Path jsonDir = out.resolve("json");
                    Files.createDirectories(jsonDir);
                    Files.writeString(
                            jsonDir.resolve(topic.id() + "-c" + (c + 1) + ".json"),
                            mapper.writerWithDefaultPrettyPrinter().writeValueAsString(plan));
                }

                Path base = out.resolve("svg").resolve(topic.id() + "-c" + (c + 1));
                Files.createDirectories(base);
                int stages = plan.get("stages").size();
                List<String> stageSnippets = new ArrayList<>();
                for (int s = 0; s < stages; s++) {
                    String coloured = svgWriter.renderStage(plan, s, SvgWriter.Mode.COLOURED);
                    String outline = svgWriter.renderStage(plan, s, SvgWriter.Mode.OUTLINE);
                    Files.writeString(base.resolve("stage-" + s + "-colour.svg"), coloured);
                    Files.writeString(base.resolve("stage-" + s + "-outline.svg"), outline);
                    if (s == stages - 1 || s < 4) {
                        stageSnippets.add(coloured.replace("<svg", "<svg width=\"64\" height=\"64\""));
                    }
                }
                String finalSvg = svgWriter.renderStage(plan, stages - 1, SvgWriter.Mode.COLOURED);
                views.add(new ContactSheetBuilder.CandidateView(
                        topic.id(), c, finalSvg, stageSnippets, ok, vr.errors()));
            }
        }

        SpikeRunMetrics metrics = new SpikeRunMetrics(
                mock ? "mock" : "live",
                live,
                live ? model : "n/a",
                total,
                validCount,
                total == 0 ? 0 : (100.0 * validCount / total),
                cost);
        String html = ContactSheetBuilder.buildHtml("Kids Klub artwork spike contact sheet", views, metrics);
        Path sheet = out.resolve("contact-sheet.html");
        Files.writeString(sheet, html);
        Files.writeString(out.resolve("metrics.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(metrics));
        System.out.println("Wrote " + sheet.toAbsolutePath());
        System.out.println(metrics);
    }

    private static String formatFeedback(List<String> errors, int max) {
        if (errors == null || errors.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int n = Math.min(max, errors.size());
        for (int i = 0; i < n; i++) {
            sb.append("- ").append(errors.get(i)).append('\n');
        }
        if (errors.size() > n) {
            sb.append("- … and ").append(errors.size() - n).append(" more\n");
        }
        return sb.toString();
    }

    private static Optional<String> topicFilter(String[] args) {
        for (int i = 0; i < args.length - 1; i++) {
            if ("--topic".equalsIgnoreCase(args[i])) {
                return Optional.of(args[i + 1].toLowerCase(Locale.ROOT));
            }
        }
        return Optional.empty();
    }

    private static List<TopicRecord> readTopics(Path csv) throws IOException {
        List<String> lines = Files.readAllLines(csv);
        List<TopicRecord> topics = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (!line.isEmpty()) {
                topics.add(TopicRecord.fromCsvLine(line));
            }
        }
        return topics;
    }
}