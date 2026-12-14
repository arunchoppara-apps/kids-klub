package com.kidsklub.spike.artwork;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class SpikePaths {

    private SpikePaths() {}

    public static Path artworkRoot() {
        Path cwd = Paths.get("").toAbsolutePath();
        Path direct = cwd.resolve("spike/artwork");
        if (direct.resolve("topics.csv").toFile().exists()) {
            return direct;
        }
        Path nested = cwd.resolve("kids-klub/spike/artwork");
        if (nested.resolve("topics.csv").toFile().exists()) {
            return nested;
        }
        return direct;
    }

    public static Path outputRoot() {
        return Paths.get("target/spike");
    }
}