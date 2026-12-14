package com.kidsklub.catalog.web;

import com.kidsklub.catalog.api.CategoryQueryApi;
import com.kidsklub.catalog.domain.ContentType;
import com.kidsklub.catalog.service.CategoryService;
import com.kidsklub.security.web.SecurityCurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/categories")
@PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
public class CategoryController {

    private final CategoryQueryApi categoryQuery;
    private final CategoryService categoryService;

    public CategoryController(CategoryQueryApi categoryQuery, CategoryService categoryService) {
        this.categoryQuery = categoryQuery;
        this.categoryService = categoryService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", "Categories");
        model.addAttribute("tree", categoryQuery.categoryTree(false));
        return "catalog/categories/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        prepareForm(model, new CategoryForm(), null, false);
        return "catalog/categories/form";
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("categoryForm") CategoryForm form,
            BindingResult binding,
            Model model,
            RedirectAttributes flash) {
        if (binding.hasErrors()) {
            prepareForm(model, form, null, false);
            return "catalog/categories/form";
        }
        try {
            categoryService.create(form.toCommand(), SecurityCurrentUser.username());
        } catch (IllegalArgumentException ex) {
            binding.reject("category.error", ex.getMessage());
            prepareForm(model, form, null, false);
            return "catalog/categories/form";
        }
        flash.addFlashAttribute("toastSuccess", "Category created");
        return "redirect:/categories";
    }

    @GetMapping("/{publicId}/edit")
    public String editForm(@PathVariable UUID publicId, Model model) {
        var dto = categoryService.requireCategory(publicId);
        CategoryForm form = new CategoryForm();
        form.setName(dto.name());
        form.setParentPublicId(dto.parentPublicId());
        form.setSlug(dto.slug());
        form.setDescription(dto.description());
        form.setContentType(dto.contentType());
        form.setPromptGuidance(dto.promptGuidance());
        form.setIcon(dto.icon());
        form.setDisplayOrder(dto.displayOrder());
        form.setActive(dto.active());
        prepareForm(model, form, publicId, true);
        return "catalog/categories/form";
    }

    @PostMapping("/{publicId}")
    public String update(
            @PathVariable UUID publicId,
            @Valid @ModelAttribute("categoryForm") CategoryForm form,
            BindingResult binding,
            Model model,
            RedirectAttributes flash) {
        if (binding.hasErrors()) {
            prepareForm(model, form, publicId, true);
            return "catalog/categories/form";
        }
        try {
            categoryService.update(publicId, form.toCommand(), SecurityCurrentUser.username());
        } catch (IllegalArgumentException ex) {
            binding.reject("category.error", ex.getMessage());
            prepareForm(model, form, publicId, true);
            return "catalog/categories/form";
        }
        flash.addFlashAttribute("toastSuccess", "Category updated");
        return "redirect:/categories";
    }

    @PostMapping("/{publicId}/deactivate")
    public String deactivate(@PathVariable UUID publicId, RedirectAttributes flash) {
        try {
            categoryService.deactivate(publicId, SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Category deactivated");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/categories";
    }

    @PostMapping("/{publicId}/delete")
    public String delete(@PathVariable UUID publicId, RedirectAttributes flash) {
        try {
            categoryService.delete(publicId, SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Category deleted");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/categories";
    }

    private void prepareForm(Model model, CategoryForm form, UUID publicId, boolean editing) {
        model.addAttribute("pageTitle", editing ? "Edit category" : "New category");
        model.addAttribute("categoryForm", form);
        model.addAttribute("contentTypes", ContentType.values());
        model.addAttribute("parentOptions", categoryService.listForParentSelect(publicId));
        model.addAttribute("editing", editing);
        model.addAttribute("publicId", publicId);
    }
}