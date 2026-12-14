package com.kidsklub.security.web;

import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.service.UserService;
import jakarta.validation.Valid;
import java.util.UUID;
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
@RequestMapping("/settings/users")
public class UserAdminController {

  private final UserService userService;

  public UserAdminController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping
  public String list(Model model) {
    model.addAttribute("pageTitle", "Users");
    model.addAttribute("users", userService.listUsers());
    return "settings/users/list";
  }

  @GetMapping("/new")
  public String createForm(Model model) {
    model.addAttribute("pageTitle", "New user");
    model.addAttribute("userForm", new UserForm());
    model.addAttribute("roles", Role.values());
    model.addAttribute("editing", false);
    return "settings/users/form";
  }

  @PostMapping
  public String create(
      @Valid @ModelAttribute("userForm") UserForm form,
      BindingResult binding,
      RedirectAttributes flash) {
    if (binding.hasErrors()) {
      return "settings/users/form";
    }
    try {
      userService.create(form, SecurityCurrentUser.username());
    } catch (IllegalArgumentException ex) {
      binding.reject("user.error", ex.getMessage());
      return "settings/users/form";
    }
    flash.addFlashAttribute("toastSuccess", "User created");
    return "redirect:/settings/users";
  }

  @GetMapping("/{publicId}/edit")
  public String editForm(@PathVariable UUID publicId, Model model) {
    AppUser user = userService.requireUser(publicId);
    UserForm form = toForm(user);
    model.addAttribute("pageTitle", "Edit user");
    model.addAttribute("userForm", form);
    model.addAttribute("roles", Role.values());
    model.addAttribute("editing", true);
    model.addAttribute("publicId", publicId);
    return "settings/users/form";
  }

  @PostMapping("/{publicId}")
  public String update(
      @PathVariable UUID publicId,
      @Valid @ModelAttribute("userForm") UserForm form,
      BindingResult binding,
      RedirectAttributes flash) {
    if (binding.hasErrors()) {
      return "settings/users/form";
    }
    try {
      userService.update(publicId, form, SecurityCurrentUser.username(), SecurityCurrentUser.publicId());
    } catch (IllegalArgumentException ex) {
      binding.reject("user.error", ex.getMessage());
      return "settings/users/form";
    }
    flash.addFlashAttribute("toastSuccess", "User updated");
    return "redirect:/settings/users";
  }

  @PostMapping("/{publicId}/unlock")
  public String unlock(@PathVariable UUID publicId, RedirectAttributes flash) {
    userService.unlock(publicId, SecurityCurrentUser.username());
    flash.addFlashAttribute("toastSuccess", "User unlocked");
    return "redirect:/settings/users/" + publicId + "/edit";
  }

  @PostMapping("/{publicId}/reset-password")
  public String resetPassword(
      @PathVariable UUID publicId, @ModelAttribute("newPassword") String newPassword, RedirectAttributes flash) {
    try {
      userService.resetPassword(publicId, newPassword, SecurityCurrentUser.username());
      flash.addFlashAttribute("toastSuccess", "Password reset");
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("toastError", ex.getMessage());
    }
    return "redirect:/settings/users/" + publicId + "/edit";
  }

  private static UserForm toForm(AppUser user) {
    UserForm form = new UserForm();
    form.setUsername(user.getUsername());
    form.setEmail(user.getEmail());
    form.setDisplayName(user.getDisplayName());
    form.setEnabled(user.isEnabled());
    form.setLockedUntil(user.getLockedUntil());
    form.setRoles(
        user.getRoles().stream().map(r -> r.getRole()).collect(java.util.stream.Collectors.toSet()));
    return form;
  }
}