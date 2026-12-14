package com.kidsklub.spike.artwork;

import java.util.Arrays;
import java.util.List;

public record TopicRecord(String id, String category, String title, String difficulty, List<String> stageKeys) {

    static TopicRecord fromCsvLine(String line) {
        String[] parts = line.split(",", -1);
        if (parts.length < 5) {
            throw new IllegalArgumentException("Bad topics.csv line: " + line);
        }
        List<String> keys = Arrays.asList(parts[4].split("\\|"));
        return new TopicRecord(parts[0], parts[1], parts[2], parts[3], keys);
    }
}