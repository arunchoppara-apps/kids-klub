package com.kidsklub.security.web;

import com.kidsklub.security.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserForm {

  @NotBlank
  @Size(max = 100)
  private String username;

  @NotBlank
  @Email
  @Size(max = 255)
  private String email;

  @NotBlank
  @Size(max = 150)
  private String displayName;

  private String password;

  private boolean enabled = true;

  @NotEmpty
  private Set<Role> roles;

  private Instant lockedUntil;
}