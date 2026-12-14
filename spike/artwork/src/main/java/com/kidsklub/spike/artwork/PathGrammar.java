package com.kidsklub.spike.artwork;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Validates SVG path {@code d} for the shape-first spike rules (M L C Q Z only, max 6 segments). */
public final class PathGrammar {

    private static final Pattern TOKEN =
            Pattern.compile("([MmLlCcQqZz])|(-?(?:\\d+\\.\\d+|\\.\\d+|\\d+)(?:[eE][+-]?\\d+)?)");

    private PathGrammar() {}

    public record Result(boolean valid, int segmentCount, List<String> errors) {
        static Result ok(int segments) {
            return new Result(true, segments, List.of());
        }

        static Result fail(List<String> errors, int segments) {
            return new Result(false, segments, List.copyOf(errors));
        }
    }

    public static Result validate(String d) {
        if (d == null || d.isBlank()) {
            return Result.fail(List.of("PATH d is empty"), 0);
        }
        List<String> errors = new ArrayList<>();
        var matcher = TOKEN.matcher(d.trim());
        char cmd = 0;
        int segments = 0;
        boolean expectNumbers = false;
        int numbersNeeded = 0;
        int numbersSeen = 0;

        while (matcher.find()) {
            String letter = matcher.group(1);
            if (letter != null) {
                if (expectNumbers && numbersSeen < numbersNeeded) {
                    errors.add("PATH d: not enough numbers for command " + cmd);
                }
                cmd = letter.charAt(0);
                char upper = Character.toUpperCase(cmd);
                if (upper != 'M' && upper != 'L' && upper != 'C' && upper != 'Q' && upper != 'Z') {
                    errors.add("PATH d: disallowed command '" + cmd + "'");
                }
                if (upper == 'Z') {
                    segments++;
                    expectNumbers = false;
                    numbersNeeded = 0;
                    numbersSeen = 0;
                } else if (upper == 'M' || upper == 'L') {
                    numbersNeeded = 2;
                    numbersSeen = 0;
                    expectNumbers = true;
                    if (upper == 'L') {
                        segments++;
                    }
                } else if (upper == 'Q') {
                    numbersNeeded = 4;
                    numbersSeen = 0;
                    expectNumbers = true;
                    segments++;
                } else if (upper == 'C') {
                    numbersNeeded = 6;
                    numbersSeen = 0;
                    expectNumbers = true;
                    segments++;
                }
            } else {
                if (!expectNumbers) {
                    errors.add("PATH d: unexpected number before command");
                } else {
                    numbersSeen++;
                    if (numbersSeen >= numbersNeeded) {
                        expectNumbers = false;
                    }
                }
            }
        }
        if (expectNumbers && numbersSeen < numbersNeeded) {
            errors.add("PATH d: truncated command " + cmd);
        }
        if (segments > 6) {
            errors.add("PATH d: " + segments + " segments (max 6)");
        }
        return errors.isEmpty() ? Result.ok(segments) : Result.fail(errors, segments);
    }

    public static String normaliseForDisplay(String d) {
        return d == null ? "" : d.trim().replaceAll("\\s+", " ");
    }
}