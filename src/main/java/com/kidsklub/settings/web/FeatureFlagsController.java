package com.kidsklub.settings.web;

import com.kidsklub.security.web.SecurityCurrentUser;
import com.kidsklub.settings.service.FeatureFlagsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/settings/flags")
public class FeatureFlagsController {

    private final FeatureFlagsService featureFlags;

    public FeatureFlagsController(FeatureFlagsService featureFlags) {
        this.featureFlags = featureFlags;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", "Feature flags");
        model.addAttribute("flags", featureFlags.listFeatureFlags());
        return "settings/flags";
    }

    @PostMapping
    public String toggle(
            @RequestParam String configKey,
            @RequestParam(defaultValue = "false") boolean enabled,
            RedirectAttributes flash) {
        try {
            featureFlags.toggle(configKey, enabled, SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Feature flag updated");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/settings/flags";
    }
}