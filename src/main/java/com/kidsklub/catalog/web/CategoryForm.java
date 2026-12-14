package com.kidsklub.catalog.web;

import com.kidsklub.catalog.domain.ContentType;
import com.kidsklub.catalog.service.CategoryWriteCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryForm {

    @NotBlank
    @Size(max = 100)
    private String name;

    private UUID parentPublicId;

    @Size(max = 120)
    private String slug;

    @Size(max = 1000)
    private String description;

    private ContentType contentType = ContentType.DRAWING;

    private String promptGuidance;

    @Size(max = 60)
    private String icon;

    private int displayOrder;

    private boolean active = true;

    public CategoryWriteCommand toCommand() {
        return new CategoryWriteCommand(
                name,
                parentPublicId,
                slug,
                description,
                contentType,
                promptGuidance,
                icon,
                displayOrder,
                active);
    }
}