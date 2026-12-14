package com.kidsklub.artwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kidsklub.spike.artwork.PartsLibrary;
import com.kidsklub.spike.artwork.PlanValidatorLite;
import com.kidsklub.spike.artwork.SpikePaths;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlanValidatorLiteTest {

    private static PlanValidatorLite validator;
    private static ObjectMapper mapper;

    @BeforeAll
    static void setup() throws Exception {
        mapper = new ObjectMapper();
        Path root = SpikePaths.artworkRoot();
        PartsLibrary parts = PartsLibrary.load(root.resolve("parts.json"), mapper);
        validator = new PlanValidatorLite(root.resolve("drawing-plan.openai.schema.json"), parts, mapper);
    }

    @Test
    void elephantFixtureIsValid() throws Exception {
        var plan = mapper.readTree(SpikePaths.artworkRoot().resolve("fixtures/elephant-plan.json").toFile());
        var keys = List.of("body", "head", "ears", "legs", "face");
        var result = validator.validate(plan, keys);
        assertThat(result.valid()).as(result.errors().toString()).isTrue();
    }
}