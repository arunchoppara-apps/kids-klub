package com.kidsklub.catalog.web;

import com.kidsklub.catalog.api.TopicDto;
import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.service.TopicWriteCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TopicForm {

    @NotBlank
    @Size(max = 200)
    private String title;

    private UUID categoryPublicId;

    private String description;

    private Difficulty difficulty = Difficulty.EASY;

    private AgeGroup ageGroup = AgeGroup.AGE_3_5;

    private TopicStatus status = TopicStatus.IDEA;

    private String notes;

    /** Comma-separated in the form; normalised in the service. */
    private String keywordsText;

    private boolean confirmSimilar;

    public static TopicForm fromDto(TopicDto dto) {
        TopicForm form = new TopicForm();
        form.setTitle(dto.title());
        form.setCategoryPublicId(dto.categoryPublicId());
        form.setDescription(dto.description());
        form.setDifficulty(dto.difficulty());
        form.setAgeGroup(dto.ageGroup());
        form.setStatus(dto.status());
        form.setNotes(dto.notes());
        form.setKeywordsText(String.join(", ", dto.keywords()));
        return form;
    }

    public TopicWriteCommand toCommand() {
        return new TopicWriteCommand(
                title,
                categoryPublicId,
                description,
                difficulty,
                ageGroup,
                status,
                notes,
                parseKeywords(),
                confirmSimilar);
    }

    private List<String> parseKeywords() {
        if (keywordsText == null || keywordsText.isBlank()) {
            return List.of();
        }
        return Arrays.stream(keywordsText.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }
}