package com.kidsklub.catalog.web;

import com.kidsklub.catalog.api.CategoryQueryApi;
import com.kidsklub.catalog.api.TopicQueryApi;
import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.service.TopicCsvImporter;
import com.kidsklub.catalog.service.TopicService;
import com.kidsklub.catalog.service.TopicSimilarityException;
import com.kidsklub.security.web.SecurityCurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/topics")
public class TopicController {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final TopicQueryApi topicQuery;
    private final CategoryQueryApi categoryQuery;
    private final TopicService topicService;
    private final TopicCsvImporter csvImporter;

    public TopicController(
            TopicQueryApi topicQuery,
            CategoryQueryApi categoryQuery,
            TopicService topicService,
            TopicCsvImporter csvImporter) {
        this.topicQuery = topicQuery;
        this.categoryQuery = categoryQuery;
        this.topicService = topicService;
        this.csvImporter = csvImporter;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @GetMapping
    public String list(
            @RequestParam(required = false) UUID category,
            @RequestParam(required = false) TopicStatus status,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) AgeGroup ageGroup,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "title,asc") String sort,
            Model model) {
        Pageable pageable = pageable(page, size, sort);
        model.addAttribute("pageTitle", "Topics");
        model.addAttribute(
                "topics",
                topicQuery.searchTopics(category, status, difficulty, ageGroup, q, pageable));
        model.addAttribute("categoryTree", categoryQuery.categoryTree(true));
        model.addAttribute("statuses", TopicStatus.values());
        model.addAttribute("difficulties", Difficulty.values());
        model.addAttribute("ageGroups", AgeGroup.values());
        model.addAttribute("filterCategory", category);
        model.addAttribute("filterStatus", status);
        model.addAttribute("filterDifficulty", difficulty);
        model.addAttribute("filterAgeGroup", ageGroup);
        model.addAttribute("filterQ", q);
        model.addAttribute("sortParam", sort);
        return "catalog/topics/list";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @GetMapping("/new")
    public String createForm(@RequestParam(required = false) UUID category, Model model) {
        TopicForm form = new TopicForm();
        form.setCategoryPublicId(category);
        prepareForm(model, form, null, false);
        return "catalog/topics/form";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @GetMapping("/import")
    public String importForm(Model model) {
        model.addAttribute("pageTitle", "Import topics");
        return "catalog/topics/import";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @GetMapping("/{publicId}")
    public String detail(@PathVariable UUID publicId, Model model) {
        model.addAttribute("pageTitle", "Topic");
        model.addAttribute("topic", topicService.requireTopic(publicId));
        return "catalog/topics/detail";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping
    public String create(
            @Valid @ModelAttribute("topicForm") TopicForm form,
            BindingResult binding,
            Model model,
            RedirectAttributes flash) {
        if (binding.hasErrors()) {
            prepareForm(model, form, null, false);
            return "catalog/topics/form";
        }
        try {
            var created = topicService.create(form.toCommand(), SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Topic created");
            return "redirect:/topics/" + created.publicId();
        } catch (TopicSimilarityException ex) {
            model.addAttribute("similarWarning", ex);
            form.setConfirmSimilar(false);
            prepareForm(model, form, null, false);
            return "catalog/topics/form";
        } catch (IllegalArgumentException ex) {
            binding.reject("topic.error", ex.getMessage());
            prepareForm(model, form, null, false);
            return "catalog/topics/form";
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @GetMapping("/{publicId}/edit")
    public String editForm(@PathVariable UUID publicId, Model model) {
        TopicForm form = TopicForm.fromDto(topicService.requireTopic(publicId));
        prepareForm(model, form, publicId, true);
        return "catalog/topics/form";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/{publicId}")
    public String update(
            @PathVariable UUID publicId,
            @Valid @ModelAttribute("topicForm") TopicForm form,
            BindingResult binding,
            Model model,
            RedirectAttributes flash) {
        if (binding.hasErrors()) {
            prepareForm(model, form, publicId, true);
            return "catalog/topics/form";
        }
        try {
            topicService.update(publicId, form.toCommand(), SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Topic updated");
            return "redirect:/topics/" + publicId;
        } catch (TopicSimilarityException ex) {
            model.addAttribute("similarWarning", ex);
            form.setConfirmSimilar(false);
            prepareForm(model, form, publicId, true);
            return "catalog/topics/form";
        } catch (IllegalArgumentException ex) {
            binding.reject("topic.error", ex.getMessage());
            prepareForm(model, form, publicId, true);
            return "catalog/topics/form";
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/{publicId}/archive")
    public String archive(@PathVariable UUID publicId, RedirectAttributes flash) {
        try {
            topicService.archive(publicId, SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Topic archived");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/topics/" + publicId;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/import")
    public String importCsv(@RequestParam("file") MultipartFile file, Model model, RedirectAttributes flash) {
        if (file.isEmpty()) {
            flash.addFlashAttribute("toastError", "Choose a CSV file");
            return "redirect:/topics/import";
        }
        if (file.getSize() > TopicCsvImporter.MAX_BYTES) {
            flash.addFlashAttribute("toastError", "File exceeds 1 MB limit");
            return "redirect:/topics/import";
        }
        try {
            TopicCsvImporter.ImportReport report =
                    csvImporter.importCsv(file.getInputStream(), SecurityCurrentUser.username());
            model.addAttribute("pageTitle", "Import results");
            model.addAttribute("report", report);
            return "catalog/topics/import-result";
        } catch (Exception ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
            return "redirect:/topics/import";
        }
    }

    private void prepareForm(Model model, TopicForm form, UUID publicId, boolean editing) {
        model.addAttribute("pageTitle", editing ? "Edit topic" : "New topic");
        model.addAttribute("topicForm", form);
        model.addAttribute("categoryTree", categoryQuery.categoryTree(true));
        model.addAttribute("statuses", TopicStatus.values());
        model.addAttribute("difficulties", Difficulty.values());
        model.addAttribute("ageGroups", AgeGroup.values());
        model.addAttribute("editing", editing);
        model.addAttribute("publicId", publicId);
    }

    private static Pageable pageable(int page, int size, String sort) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Sort sortSpec = Sort.by("title").ascending();
        if (sort != null && sort.contains(",")) {
            String[] parts = sort.split(",", 2);
            Sort.Direction dir =
                    "desc".equalsIgnoreCase(parts[1].trim()) ? Sort.Direction.DESC : Sort.Direction.ASC;
            sortSpec = Sort.by(dir, parts[0].trim());
        }
        return PageRequest.of(Math.max(page, 0), safeSize, sortSpec);
    }
}