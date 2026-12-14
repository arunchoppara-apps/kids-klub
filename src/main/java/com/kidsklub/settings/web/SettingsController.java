package com.kidsklub.settings.web;

import com.kidsklub.security.web.SecurityCurrentUser;
import com.kidsklub.settings.api.AppSettings;
import com.kidsklub.settings.service.SettingsViewService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/settings")
public class SettingsController {

  private final SettingsViewService viewService;
  private final AppSettings appSettings;

  public SettingsController(SettingsViewService viewService, AppSettings appSettings) {
    this.viewService = viewService;
    this.appSettings = appSettings;
  }

  @GetMapping
  public String general(Model model) {
    model.addAttribute("pageTitle", "Settings");
    model.addAttribute("configurations", viewService.editableConfigurations());
    model.addAttribute("secretStatus", viewService.secretStatus());
    return "settings/general";
  }

  @PostMapping
  public String save(
      @RequestParam String configKey,
      @RequestParam String configValue,
      RedirectAttributes flash) {
    try {
      appSettings.saveOverride(configKey, configValue, SecurityCurrentUser.username());
      flash.addFlashAttribute("toastSuccess", "Setting saved");
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("toastError", ex.getMessage());
    }
    return "redirect:/settings";
  }
}