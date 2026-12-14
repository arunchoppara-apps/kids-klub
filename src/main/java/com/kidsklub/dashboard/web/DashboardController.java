package com.kidsklub.dashboard.web;

import com.kidsklub.dashboard.service.DashboardService;
import com.kidsklub.shared.config.ConditionalOnWebRole;
import com.kidsklub.shared.config.KidsKlubProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@ConditionalOnWebRole
public class DashboardController {

  private final KidsKlubProperties properties;
  private final Environment environment;
  private final DashboardService dashboardService;

  public DashboardController(
      KidsKlubProperties properties, Environment environment, DashboardService dashboardService) {
    this.properties = properties;
    this.environment = environment;
    this.dashboardService = dashboardService;
  }

  @GetMapping("/")
  public String dashboard(Model model) {
    model.addAttribute("pageTitle", "Dashboard");
    model.addAttribute("brandName", properties.brand().name());
    model.addAttribute(
        "environmentLabel",
        environment.getActiveProfiles().length == 0
            ? "DEFAULT"
            : String.join("/", environment.getActiveProfiles()).toUpperCase());
    model.addAttribute("dashboard", dashboardService.snapshot());
    return "dashboard/index";
  }
}