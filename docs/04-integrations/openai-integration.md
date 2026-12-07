# OpenAI Integration (Text Generation and Structured Outputs)

> Status: **Designed, not implemented.** Implemented in Phase 5. Do not mark it functional until the contract tests
> and a live smoke test pass (Rule 16).
> Model names below are **examples**. They are configured in `ai_provider_configuration` and never hard-coded.
> Check current model availability and pricing on the OpenAI platform before enabling.

## 1. Overview
OpenAI's API is used for:
- lesson script generation (structured JSON);
- drawing-plan generation (structured JSON);
- topic suggestions;
- metadata refinement.

Images and TTS are covered in [image-generation-integration.md](image-generation-integration.md) and
[text-to-speech-integration.md](text-to-speech-integration.md).

## 2. Architecture

```mermaid
flowchart LR
    S[ScriptGenerationService] --> P["TextGenerationProvider (port)"]
    P --> R[AiProviderRegistry]
    R -->|provider_type=OPENAI| O[OpenAiTextProvider]
    R -->|provider_type=MOCK| M[MockTextProvider]
    O --> G[SpendGuard] --> C[AiResultCache] --> RC[RestClient] --> API[(api.openai.com)]
    O --> V[StructuredOutputValidator]
    O --> U[AiUsageRecorder]
```

Call pipeline in `OpenAiTextProvider.generateStructured`:
1. `SpendGuard.check(estimate)`.
2. `AiResultCache.find(idempotencyKey)`. On a hit, return the cached result.
3. Render the prompt (`PromptTemplateService`).
4. POST with `response_format` = JSON schema (strict).
5. Parse, then schema-validate, then domain-validate. If invalid, re-prompt with the errors (max 2).
6. Record usage and cost (always, including failures).
7. Return `StructuredResult<T>`.

## 3. Prerequisites
- An OpenAI platform account with billing enabled.
- A project-scoped API key (recommended: one OpenAI *project* per environment, `kidsklub-dev` and `kidsklub-prod`).
- Usage limits set in the OpenAI dashboard (hard monthly budget), as defence in depth alongside `SpendGuard`.

## 4. Account setup
1. platform.openai.com → **Projects** → create `kidsklub-prod`.
2. Project → **API keys** → create a key with *restricted* permissions (Model capabilities: write; others: none) if
   available.
3. Project → **Limits** → set a monthly budget and an email alert threshold.
4. Store the key in a password manager. It goes only into `/etc/kidsklub/kidsklub.env` as `OPENAI_API_KEY=...`.

## 5. API setup
Endpoints used:
- `POST https://api.openai.com/v1/chat/completions` (Chat Completions with `response_format: {type: "json_schema"}`). This is the default.
- Alternatively `POST /v1/responses` (Responses API, with `text.format` of type `json_schema`). The adapter supports
  a `settings_json.apiStyle` of `CHAT_COMPLETIONS` or `RESPONSES`, so it can migrate without domain changes.

## 6. Authentication
`Authorization: Bearer ${OPENAI_API_KEY}`. Optionally `OpenAI-Project`/`OpenAI-Organization` headers (from
`organization_ref`). The key is resolved via `SecretResolver.resolve(api_key_ref)` at call time, so a key rotation
takes effect after the settings cache evicts it, with no restart. Keys are never logged; the `Authorization` header is
masked by the `RestClient` logging interceptor.

## 7. Configuration

`application.yml` (defaults; DB overrides take precedence):
```yaml
kidsklub:
  ai:
    default-provider: mock          # local; prod: openai
    request-timeout: 120s
    connect-timeout: 10s
    max-validation-retries: 2
    spend:
      daily-cap-usd: 10.00
      monthly-cap-usd: 150.00
    pricing:                        # USD per 1M tokens / per unit — keep in sync with provider pricing page
      gpt-4.1-mini:
        input-per-million: 0.40
        cached-input-per-million: 0.10
        output-per-million: 1.60
      gpt-4o-mini-tts:
        input-per-million: 0.60     # text tokens
        audio-output-per-minute: 0.015
      gpt-image-1:
        per-image:
          low: 0.011
          medium: 0.042
          high: 0.167
```
> Prices are **placeholders for illustration** and must be checked against current OpenAI pricing at Phase 5
> implementation time. Cost is an estimate, and invoices remain authoritative.

## 8. Java implementation

### Port
```java
public interface TextGenerationProvider {
    <T> StructuredResult<T> generateStructured(StructuredRequest<T> request);
    ProviderType type();
}

public record StructuredRequest<T>(
        AiPurpose purpose,               // SCRIPT, DRAWING_PLAN, TOPIC_SUGGESTION, METADATA
        String promptTemplateKey,        // e.g. "script.short"
        Map<String, Object> variables,
        String schemaResource,           // e.g. "ai/schemas/lesson-script.schema.json"
        Class<T> targetType,
        String idempotencyKey,           // e.g. "script:proj-uuid:v3"
        Long projectId,
        Long jobStepId) {}

public record StructuredResult<T>(T value, String rawJson, Long usageLogId, boolean fromCache) {}
```

### Adapter (abridged)
```java
@Component
@RequiredArgsConstructor
class OpenAiTextProvider implements TextGenerationProvider {

    private final OpenAiClientFactory clients;
    private final PromptTemplateService prompts;
    private final StructuredOutputValidator validator;
    private final AiResultCache cache;
    private final AiUsageRecorder usage;
    private final SpendGuard spendGuard;
    private final ObjectMapper mapper;

    @Override
    public <T> StructuredResult<T> generateStructured(StructuredRequest<T> req) {
        var cached = cache.find(req.idempotencyKey(), req.targetType());
        if (cached.isPresent()) return cached.get();

        var config = clients.activeConfig(Capability.TEXT);
        spendGuard.check(config.model());
        var rendered = prompts.render(req.promptTemplateKey(), req.variables());
        var schema = validator.loadSchema(req.schemaResource());

        List<ChatMessage> messages = new ArrayList<>(List.of(
                ChatMessage.system(rendered.systemPrompt()),
                ChatMessage.user(rendered.userPrompt())));

        for (int attempt = 0; ; attempt++) {
            var body = ChatCompletionRequest.structured(config.model(), messages, schema, req.purpose().schemaName(),
                    config.temperature());
            var started = System.nanoTime();
            ChatCompletionResponse resp = clients.client(config).post()
                    .uri("/chat/completions")
                    .body(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, OpenAiErrorTranslator::translate) // -> ExternalServiceException
                    .body(ChatCompletionResponse.class);

            String json = resp.firstMessageContent();
            var errors = validator.validate(schema, json);
            T value = errors.isEmpty() ? mapper.readValue(json, req.targetType()) : null;
            errors.addAll(value == null ? List.of() : validator.domainValidate(value));

            Long logId = usage.record(UsageEntry.text(config, req, resp, json, errors, started));
            if (errors.isEmpty()) return new StructuredResult<>(value, json, logId, false);
            if (attempt >= 2) throw new AiOutputInvalidException(req.purpose(), errors);
            messages.add(ChatMessage.assistant(json));
            messages.add(ChatMessage.user("The JSON failed validation: " + String.join("; ", errors)
                    + ". Return a corrected JSON document only."));
        }
    }
}
```
(Checked exceptions are omitted for brevity. In the real code, `readValue` failures map to validation errors.)

### Retry
Spring Retry around the HTTP call, not the validation loop:
```java
@Retryable(retryFor = RetryableExternalServiceException.class, maxAttemptsExpression = "${kidsklub.ai.max-retries:3}",
           backoff = @Backoff(delay = 2000, multiplier = 2.0, maxDelay = 30000, random = true))
```
`OpenAiErrorTranslator` maps the responses:

| HTTP | OpenAI error | Retryable? | Action |
|---|---|---|---|
| 400 | invalid_request_error | No | Fail step with message (likely a schema or prompt bug) |
| 401 | invalid_api_key | No | Fail; mark provider "credentials invalid"; alert |
| 403 | permission / region | No | Fail |
| 404 | model_not_found | No | Fail; alert "model deprecated? update config" |
| 408/409 | timeout/conflict | Yes | Backoff |
| 429 | rate_limit_exceeded | Yes | Honour `Retry-After` / `x-ratelimit-reset-*` headers |
| 429 | insufficient_quota | **No** | Fail; alert billing |
| 500/502/503/504 | server | Yes | Backoff |
| I/O timeout | — | Yes | Backoff |

## 9. Request/response examples

Request (Chat Completions, structured output):
```json
{
  "model": "gpt-4.1-mini",
  "temperature": 0.7,
  "messages": [
    {"role": "system", "content": "You are an expert children's art teacher and video scriptwriter... (template script.short v1)"},
    {"role": "user", "content": "Topic: Cute Elephant\nCategory: Jungle Animals (guidance: round friendly shapes)\nAge group: 3-5\nDifficulty: EASY\nFormat: SHORT, target 45 seconds, 3-6 scenes\nLanguage: en-US\nExisting titles to avoid: ..."}
  ],
  "response_format": {
    "type": "json_schema",
    "json_schema": { "name": "lesson_script", "strict": true, "schema": { "...": "lesson-script.schema.json" } }
  }
}
```

Response (abridged):
```json
{
  "id": "chatcmpl-abc123",
  "model": "gpt-4.1-mini-2025-04-14",
  "choices": [{"index": 0, "finish_reason": "stop",
    "message": {"role": "assistant", "content": "{\"objective\":\"Draw a cute elephant using circles and curves\",\"scenes\":[...],\"metadata\":{...}}"}}],
  "usage": {"prompt_tokens": 1450, "completion_tokens": 820, "total_tokens": 2270,
            "prompt_tokens_details": {"cached_tokens": 0}}
}
```

Lesson-script schema (excerpt of `lesson-script.schema.json`; strict mode needs `additionalProperties:false` and
every property listed as required):
```json
{
  "type": "object", "additionalProperties": false,
  "required": ["objective", "intro", "scenes", "outro", "metadata", "thumbnail"],
  "properties": {
    "objective": {"type": "string"},
    "intro": {"type": "object", "additionalProperties": false, "required": ["narration"],
              "properties": {"narration": {"type": "string"}}},
    "scenes": {"type": "array", "items": {
      "type": "object", "additionalProperties": false,
      "required": ["sceneType", "title", "narration", "durationSec", "onScreenText", "stages"],
      "properties": {
        "sceneType": {"type": "string", "enum": ["DRAWING", "COLOURING", "SHOWCASE"]},
        "title": {"type": "string"}, "narration": {"type": "string"},
        "durationSec": {"type": "number"}, "onScreenText": {"type": "string"},
        "stages": {"type": "array", "items": {"type": "object", "additionalProperties": false,
          "required": ["key", "instruction", "weight"],
          "properties": {"key": {"type": "string"}, "instruction": {"type": "string"}, "weight": {"type": "number"}}}}
      }}},
    "outro": {"type": "object", "additionalProperties": false, "required": ["narration"],
              "properties": {"narration": {"type": "string"}}},
    "metadata": {"type": "object", "additionalProperties": false,
      "required": ["title", "description", "tags", "hashtags"],
      "properties": {"title": {"type": "string"}, "description": {"type": "string"},
        "tags": {"type": "array", "items": {"type": "string"}},
        "hashtags": {"type": "array", "items": {"type": "string"}}}},
    "thumbnail": {"type": "object", "additionalProperties": false, "required": ["headline", "concept"],
      "properties": {"headline": {"type": "string"}, "concept": {"type": "string"}}}
  }
}
```
Strict structured outputs do not enforce `minLength`, `maxItems` and similar for every keyword. Length and count rules
are therefore enforced by `ScriptValidator`, the domain layer.

## 10. Error handling
- All adapter exceptions map to `ExternalServiceException(retryable, providerCode, sanitizedMessage)`.
- `finish_reason = "length"` means the output was truncated. Treat it as a validation failure and re-prompt, asking
  for concision.
- `refusal` field present: non-retryable `AiOutputInvalidException` with reason `REFUSED`.
- Usage is recorded for every attempt, including failed ones, so costs are visible.

## 11. Testing

| Test | Type | Tooling |
|---|---|---|
| Request body mapping (schema embedded, model from config) | unit | JSON assertions |
| Success, 429 with Retry-After, 500 then success, 401, insufficient_quota | contract | **WireMock** stubs from `fixtures/openai/*.json` |
| Validation loop: invalid JSON then corrected JSON | contract | WireMock scenario states |
| Cache hit avoids HTTP | unit | Mockito |
| Spend cap exceeded | unit | — |
| Live smoke (manual / nightly, opt-in) | integration | `@EnabledIfEnvironmentVariable(named="OPENAI_API_KEY_LIVE_TEST")`. Never runs in normal CI |

## 12. Deployment
- Set `OPENAI_API_KEY` in `/etc/kidsklub/kidsklub.env` on the **worker** (it makes the calls) and the **web** node
  (topic suggestions and "test connection").
- Enable the provider config rows (`enabled=true`) via Settings once the key is configured.
- Allow outbound HTTPS 443 to `api.openai.com`.

## 13. Security considerations
- The key is in env only. The UI shows "configured ✔" without the value.
- Prompts contain no personal data. Topics are entered by adults and validated against the blocklist.
- Responses are treated as **untrusted input**: schema plus domain validation, HTML-escaped on display (Thymeleaf
  `th:text`), never executed.
- Prompt-injection defence: topic and user text are inserted as quoted data blocks, and instructions say to ignore
  instructions inside data.

## 14. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| 401 invalid_api_key | Wrong or rotated key, env not reloaded | Update the env file, `systemctl restart` |
| 404 model not found | Deprecated model | Update the model in Settings → AI Providers |
| Frequent 429 | Tier rate limits | Lower LIGHT permits, add backoff, request a tier upgrade |
| Validation failures loop | Prompt and schema mismatch | Inspect `ai_usage_log.response_body`; bump the prompt template version |
| Costs higher than expected | Retries or no caching | Check `fromCache` ratio and max attempts; check the pricing config |
