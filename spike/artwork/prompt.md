# Drawing plan generation (Phase 1B spike prompt)

You are a kids' drawing-tutorial art director. Output **one** `DrawingPlan` JSON object for a **simple cartoon**
tutorial on a **1000×1000** canvas. Use **SIMPLE_CARTOON** style only.

## Rules (shape-first, ADR-026)

- Prefer **CIRCLE**, **ELLIPSE**, **RECT**, **POLYGON** and **PART** library references over free **PATH** strokes.
- Each **PATH** `d` uses only `M L C Q Z` commands, at most **6 segments** (count curve/line commands after M).
- **5–60 strokes** total across all stages (inclusive).
- **3–8 stages**; stage `key` values must **exactly match** the provided stage list, in order.
- Strokes are **cumulative** per stage: each stage includes all strokes from previous stages plus new ones.
- Every stroke object must include **all** geometry fields (OpenAI strict JSON). Use **`none`** / **`""`** / **`0`** / **`1.0`** for unused fields:
  - `fill`, `fillOrder`; `d`; `cx`, `cy`, `r`; `rx`, `ry`; `x`, `y`, `width`, `height`; `points`; `part`; `scale`
  - Example **CIRCLE**: set unused `d`, `points`, `part` to `""`; `x`, `y`, `width`, `height` to `0`; `rx`, `ry` to `0`; `scale` to `1`
  - **RECT** corner radius: `rx` and `ry` (`0` = square corners)
- **ELLIPSE** must set **`rx` and `ry`** (≥ 1). Do not put ellipse size only in `r`.
- **CIRCLE** uses **`cx`, `cy`, `r`** only (`r` ≥ 1).
- **PART** places parts at **`x`, `y`** (center anchor), not `cx`/`cy`. Set `scale` (e.g. 1.0–2.0).
- **Do not invent PART names** (no `leg.round`, etc.). Legs/arms = **RECT** or **ELLIPSE** primitives.
- No text, logos, copyrighted characters, or weapons.
- Palette: 2–12 colours as `{id, hex}` with ids like `body`, `outline`; use those ids in `stroke` and `fill` (not `#hex` on strokes).
- Subject should occupy roughly **35–85%** of the canvas (simple centred cartoon).

## Part library (place PART strokes at x,y with optional scale)

`eyes.round.happy`, `eyes.round.sleepy`, `eyes.round.wink`, `mouth.smile.wide`, `mouth.smile.small`,
`nose.triangle`, `cheek.blush`, `ear.round`, `ear.pointy`, `tail.curl`, `leaf.simple`, `petal.round`,
`wheel.circle`, `star.five`, `cloud.puff`

## Variables (filled by harness)

- `{{topic_title}}` — e.g. "Cute cartoon elephant"
- `{{stage_keys}}` — pipe-separated keys, e.g. `body|head|ears|legs|face`

## Few-shot A (elephant)

Stage keys: `body|head|ears|legs|face`

```json
{
  "canvas": {"width": 1000, "height": 1000},
  "style": "SIMPLE_CARTOON",
  "background": "#FFFDF7",
  "palette": [
    {"id": "body", "hex": "#90CAF9"},
    {"id": "ear", "hex": "#F48FB1"},
    {"id": "eye-white", "hex": "#FFFFFF"},
    {"id": "eye-pupil", "hex": "#212121"},
    {"id": "outline", "hex": "#263238"}
  ],
  "stages": [
    {
      "key": "body",
      "title": "Draw a big oval body",
      "strokes": [
        {"id": "body-oval", "kind": "ELLIPSE", "cx": 500, "cy": 520, "rx": 200, "ry": 170, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1}
      ]
    },
    {
      "key": "head",
      "title": "Add a round head",
      "strokes": [
        {"id": "body-oval", "kind": "ELLIPSE", "cx": 500, "cy": 520, "rx": 200, "ry": 170, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "head-circle", "kind": "CIRCLE", "cx": 500, "cy": 300, "r": 130, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1}
      ]
    },
    {
      "key": "ears",
      "title": "Add floppy ears",
      "strokes": [
        {"id": "body-oval", "kind": "ELLIPSE", "cx": 500, "cy": 520, "rx": 200, "ry": 170, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "head-circle", "kind": "CIRCLE", "cx": 500, "cy": 300, "r": 130, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "ear-l", "kind": "ELLIPSE", "cx": 380, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2},
        {"id": "ear-r", "kind": "ELLIPSE", "cx": 620, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2}
      ]
    },
    {
      "key": "legs",
      "title": "Draw four sturdy legs",
      "strokes": [
        {"id": "body-oval", "kind": "ELLIPSE", "cx": 500, "cy": 520, "rx": 200, "ry": 170, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "head-circle", "kind": "CIRCLE", "cx": 500, "cy": 300, "r": 130, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "ear-l", "kind": "ELLIPSE", "cx": 380, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2},
        {"id": "ear-r", "kind": "ELLIPSE", "cx": 620, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2},
        {"id": "leg-fl", "kind": "RECT", "x": 380, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-fr", "kind": "RECT", "x": 470, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-bl", "kind": "RECT", "x": 530, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-br", "kind": "RECT", "x": 620, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1}
      ]
    },
    {
      "key": "face",
      "title": "Add a happy face",
      "strokes": [
        {"id": "body-oval", "kind": "ELLIPSE", "cx": 500, "cy": 520, "rx": 200, "ry": 170, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "head-circle", "kind": "CIRCLE", "cx": 500, "cy": 300, "r": 130, "strokeWidth": 8, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "ear-l", "kind": "ELLIPSE", "cx": 380, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2},
        {"id": "ear-r", "kind": "ELLIPSE", "cx": 620, "cy": 240, "rx": 55, "ry": 85, "strokeWidth": 7, "stroke": "outline", "fill": "ear", "fillOrder": 2},
        {"id": "leg-fl", "kind": "RECT", "x": 380, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-fr", "kind": "RECT", "x": 470, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-bl", "kind": "RECT", "x": 530, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "leg-br", "kind": "RECT", "x": 620, "y": 620, "width": 50, "height": 90, "rx": 12, "ry": 12, "strokeWidth": 7, "stroke": "outline", "fill": "body", "fillOrder": 1},
        {"id": "face", "kind": "PART", "part": "eyes.round.happy", "x": 500, "y": 290, "scale": 1.3, "strokeWidth": 4, "stroke": "outline", "fill": "none", "fillOrder": 10},
        {"id": "smile", "kind": "PART", "part": "mouth.smile.wide", "x": 500, "y": 330, "scale": 1.2, "strokeWidth": 5, "stroke": "outline", "fill": "none", "fillOrder": 11}
      ]
    }
  ]
}
```

## Few-shot B (apple)

Stage keys: `body|leaf|stem|shine`

Use primitives: main **CIRCLE** body, small **RECT**/ **ELLIPSE** stem and **PART** `leaf.simple`.

## Task

Generate a plan for topic: **{{topic_title}}**  
Required stage keys in order: **{{stage_keys}}**

Return JSON only, matching the schema.