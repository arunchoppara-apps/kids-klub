# Product Vision

> Working product name: **Kids Klub Studio** (internal admin platform).
> Public brand (YouTube channel): see [branding-and-domains.md](../08-product-roadmap/branding-and-domains.md). Recommended: **DoodleKlub**.

## 1. Problem statement

Producing a high-quality children's drawing tutorial video by hand needs a script, original artwork, a staged
drawing sequence, animation, narration, music, editing, a thumbnail, SEO metadata, and a YouTube upload. A single
creator spends 4–10 hours per long-form video. That limits a channel to a few uploads per week, and a lot of the time
goes on repetitive production work rather than creative and educational decisions.

## 2. Vision

Kids Klub Studio is a web-based **production studio for adults** who run children's creative-learning channels. An
operator enters a topic such as *"Draw a cute elephant"*. The platform then:

1. Plans an original, age-appropriate drawing lesson (script, stages, narration, metadata).
2. Builds the artwork as a **controllable vector drawing plan**, so every stroke can be animated.
3. Animates the drawing stroke by stroke, then colours it in.
4. Narrates it with a friendly AI voice, mixes in licensed music and sound effects.
5. Renders Shorts (9:16), standard videos (16:9) and compilations as H.264/AAC MP4.
6. Validates quality automatically and routes the video to a **human reviewer**.
7. Uploads approved videos to YouTube with correct **Made for Kids** designation, then schedules and tracks them.

The human stays in control of *what* is published. The platform automates *how* it is produced.

## 3. Objectives and success metrics

| Objective | Metric (MVP target) |
|---|---|
| Reduce production effort | Topic → approval-ready Short in ≤ 15 min wall-clock, ≤ 5 min human time |
| Reduce production effort | Topic → approval-ready standard video in ≤ 45 min wall-clock, ≤ 15 min human time |
| Consistent quality | ≥ 90 % of rendered videos pass automated quality checks first time |
| Safe publishing | 0 videos published without passing mandatory checks + human approval (default) |
| Cost visibility | AI cost per video tracked to 4 decimal places, visible on dashboard |
| Reliability | Jobs survive restarts; failed steps retry without redoing completed steps |
| Originality | No duplicate topic per category; every script/artwork stored with prompts and provenance |

## 4. Target users

Adults only. See [user-roles-and-use-cases.md](user-roles-and-use-cases.md).

- **Channel owner / administrator**: configures the platform, providers, channels, and users.
- **Content manager**: plans categories and topics, triggers generation, edits scripts.
- **Reviewer**: checks finished videos for quality, accuracy, and child safety, then approves or rejects them.

Children are the **audience of the published videos**. They never interact with the platform.

## 5. Content formats

| Format | Aspect | Resolution | Target duration | Character |
|---|---|---|---|---|
| Short | 9:16 | 1080×1920 | 20–60 s (configurable, max 180 s) | Fast, single subject, minimal narration |
| Standard | 16:9 | 1920×1080 | 3–8 min (configurable) | Detailed steps, colouring, final showcase |
| Compilation | 16:9 | 1920×1080 | 10–30 min (configurable) | Several related approved tutorials, continuous music |

## 6. Content scope evolution

MVP: step-by-step **drawing tutorials** (animals, birds, fruits, vegetables, vehicles, simple characters, festivals).
Later: alphabet and number drawing, colouring activities, simple crafts, printable worksheets, and multilingual
narration. The domain model uses a generic **content type** and **category tree**, so new kinds of lesson can be
added without redesigning it.

## 7. Guiding product principles

1. **Quality and originality over volume.** YouTube's monetisation policies exclude mass-produced, repetitive
   ("inauthentic") content, and low-value kids' content damages trust. The workflow pushes towards educational
   coherence: lesson objectives, age-appropriate steps, variety tracking, and human review.
2. **Human approval by default.** Auto-publishing is a per-channel feature flag. It is off by default and can never
   bypass failed mandatory checks.
3. **Child safety and compliance.** COPPA/YouTube "Made for Kids" designation, no personal data about children,
   AI-voice and synthetic-content disclosure where required.
4. **Provider independence.** Every AI or media provider sits behind an interface and can be swapped by configuration.
5. **Transparency of cost and provenance.** Every AI call is logged with model, tokens, cost and prompt version.
