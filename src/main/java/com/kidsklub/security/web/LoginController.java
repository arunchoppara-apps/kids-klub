package com.kidsklub.security.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

  @GetMapping("/login")
  public String login(
      @RequestParam(required = false) String error,
      @RequestParam(required = false) String ratelimit,
      @RequestParam(required = false) String logout,
      HttpServletRequest request,
      Model model) {
    model.addAttribute("pageTitle", "Sign in");
    Object sessionError = request.getSession(false) == null ? null : request.getSession().getAttribute("loginError");
    model.addAttribute(
        "showLoginError", error != null || sessionError != null);
    model.addAttribute("showRateLimit", ratelimit != null);
    model.addAttribute("showLogout", logout != null);
    model.addAttribute("loginError", LoginPreAuthenticationFilter.GENERIC_MESSAGE);
    model.addAttribute("rateLimitMessage", LoginPreAuthenticationFilter.RATE_LIMIT_MESSAGE);
    return "security/login";
  }
}