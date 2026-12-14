package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class TopicCsvImporter {

    public static final int MAX_ROWS = 1_000;
    public static final long MAX_BYTES = 1_024 * 1_024;

    private final ArtCategoryRepository categories;
    private final TopicService topicService;

    public TopicCsvImporter(ArtCategoryRepository categories, TopicService topicService) {
        this.categories = categories;
        this.topicService = topicService;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public ImportReport importCsv(InputStream input, String actorUsername) throws IOException {
        List<ImportRowResult> rows = new ArrayList<>();
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null) {
                throw new IllegalArgumentException("CSV file is empty");
            }
            validateHeader(header);
            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (rowNum - 1 > MAX_ROWS) {
                    throw new IllegalArgumentException("CSV exceeds maximum of " + MAX_ROWS + " data rows");
                }
                if (line.isBlank()) {
                    continue;
                }
                rows.add(importRow(line, rowNum, actorUsername));
            }
        }
        long ok = rows.stream().filter(ImportRowResult::success).count();
        return new ImportReport(rows.size(), ok, rows);
    }

    private ImportRowResult importRow(String line, int rowNum, String actorUsername) {
        List<String> cells = parseCsvLine(line);
        if (cells.size() < 4) {
            return ImportRowResult.failure(rowNum, line, "Expected at least 4 columns");
        }
        try {
            String title = cells.get(0).trim();
            String categorySlug = cells.get(1).trim();
            Difficulty difficulty = Difficulty.valueOf(cells.get(2).trim().toUpperCase(Locale.ROOT));
            AgeGroup ageGroup = AgeGroup.valueOf(cells.get(3).trim().toUpperCase(Locale.ROOT));
            List<String> keywords =
                    cells.size() > 4 && StringUtils.hasText(cells.get(4))
                            ? Arrays.stream(cells.get(4).split(";"))
                                    .map(String::trim)
                                    .filter(StringUtils::hasText)
                                    .toList()
                            : List.of();
            ArtCategory category =
                    categories
                            .findBySlug(categorySlug)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown category slug: " + categorySlug));
            TopicWriteCommand command =
                    new TopicWriteCommand(
                            title,
                            category.getPublicId(),
                            null,
                            difficulty,
                            ageGroup,
                            TopicStatus.IDEA,
                            null,
                            keywords,
                            true);
            topicService.create(command, actorUsername);
            return ImportRowResult.success(rowNum, title);
        } catch (RuntimeException ex) {
            return ImportRowResult.failure(rowNum, line, ex.getMessage());
        }
    }

    private static void validateHeader(String header) {
        String normalised = header.trim().toLowerCase(Locale.ROOT);
        if (!normalised.startsWith("title")) {
            throw new IllegalArgumentException("CSV header must start with title,category_slug,difficulty,age_group");
        }
    }

    static List<String> parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }

    public record ImportReport(long totalRows, long successCount, List<ImportRowResult> rows) {}

    public record ImportRowResult(int rowNumber, String titleOrLine, boolean success, String message) {

        static ImportRowResult success(int rowNumber, String title) {
            return new ImportRowResult(rowNumber, title, true, "Imported");
        }

        static ImportRowResult failure(int rowNumber, String line, String message) {
            return new ImportRowResult(rowNumber, line, false, message);
        }
    }
}