package com.kidsklub.security.web;

import com.kidsklub.security.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/account/password")
public class PasswordChangeController {

  private final UserService userService;

  public PasswordChangeController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping
  public String form(Model model) {
    model.addAttribute("pageTitle", "Change password");
    model.addAttribute("passwordForm", new PasswordChangeForm());
    return "account/password";
  }

  @PostMapping
  public String submit(
      @Valid @ModelAttribute("passwordForm") PasswordChangeForm form,
      BindingResult binding,
      RedirectAttributes flash) {
    if (binding.hasErrors()) {
      return "account/password";
    }
    if (!form.getNewPassword().equals(form.getConfirmPassword())) {
      binding.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match");
      return "account/password";
    }
    try {
      userService.changeOwnPassword(
          SecurityCurrentUser.publicId(), form.getCurrentPassword(), form.getNewPassword());
    } catch (IllegalArgumentException ex) {
      binding.reject("password.error", ex.getMessage());
      return "account/password";
    }
    flash.addFlashAttribute("toastSuccess", "Password updated");
    return "redirect:/account/password";
  }
}