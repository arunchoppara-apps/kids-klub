package com.kidsklub.spike.artwork;

import java.util.List;

public final class ContactSheetBuilder {

    private ContactSheetBuilder() {}

    public record CandidateView(
            String topicId,
            int index,
            String colouredSvg,
            List<String> stageSvgRefs,
            boolean valid,
            List<String> validationErrors) {}

    public static String buildHtml(String title, List<CandidateView> views, SpikeRunMetrics metrics) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>")
                .append(SvgWriter.escapeAttr(title))
                .append("</title><style>")
                .append("body{font-family:system-ui,sans-serif;margin:1rem;background:#f5f5f5;}")
                .append(".topic{background:#fff;margin:1rem 0;padding:1rem;border-radius:8px;}")
                .append(".cands{display:flex;gap:1rem;flex-wrap:wrap;}")
                .append(".cand{border:1px solid #ddd;padding:.5rem;border-radius:6px;}")
                .append(".invalid{opacity:.85;border-color:#c62828;}")
                .append(".errs{font-size:.75rem;color:#b71c1c;max-width:220px;margin:.25rem 0;}")
                .append(".stages{display:flex;gap:.25rem;margin-top:.5rem;}")
                .append(".stages svg{height:64px;width:64px;border:1px solid #eee;}")
                .append("svg.final{max-width:220px;height:auto;}")
                .append("</style></head><body>");
        sb.append("<h1>").append(SvgWriter.escapeAttr(title)).append("</h1>");
        sb.append("<p>Mode: ").append(metrics.mode()).append(" | candidates: ")
                .append(metrics.totalCandidates())
                .append(" | valid: ")
                .append(metrics.validCandidates())
                .append(" (")
                .append(String.format("%.1f%%", metrics.validRatePercent()))
                .append(")</p>");
        if (metrics.liveRun()) {
            sb.append("<p>Model: ")
                    .append(SvgWriter.escapeAttr(metrics.model()))
                    .append(" | est. cost USD: ")
                    .append(String.format("%.4f", metrics.totalCostUsd()))
                    .append("</p>");
        }
        String current = null;
        for (CandidateView v : views) {
            if (!v.topicId().equals(current)) {
                if (current != null) {
                    sb.append("</div>");
                }
                current = v.topicId();
                sb.append("<div class=\"topic\"><h2>").append(SvgWriter.escapeAttr(current)).append("</h2><div class=\"cands\">");
            }
            sb.append("<div class=\"cand").append(v.valid() ? "" : " invalid").append("\">");
            sb.append("<motion-caption>Candidate ").append(v.index() + 1);
            if (!v.valid()) {
                sb.append(" (invalid)");
            }
            sb.append("</motion-caption>");
            if (!v.valid() && v.validationErrors() != null && !v.validationErrors().isEmpty()) {
                sb.append("<ul class=\"errs\">");
                int n = Math.min(5, v.validationErrors().size());
                for (int i = 0; i < n; i++) {
                    sb.append("<li>")
                            .append(SvgWriter.escapeAttr(v.validationErrors().get(i)))
                            .append("</li>");
                }
                if (v.validationErrors().size() > n) {
                    sb.append("<li>… +")
                            .append(v.validationErrors().size() - n)
                            .append(" more</li>");
                }
                sb.append("</ul>");
            }
            sb.append(v.colouredSvg().replace("<svg", "<svg class=\"final\""));
            sb.append("<div class=\"stages\">");
            for (String stageSvg : v.stageSvgRefs()) {
                sb.append(stageSvg);
            }
            sb.append("</div></div>");
        }
        if (current != null) {
            sb.append("</div></div>");
        }
        sb.append("</body></html>");
        return sb.toString().replace("<motion-caption>", "<p>").replace("</motion-caption>", "</p>");
    }
}