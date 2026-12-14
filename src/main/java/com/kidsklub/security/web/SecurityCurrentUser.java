package com.kidsklub.security.web;

import com.kidsklub.security.service.KidsKlubUserDetails;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityCurrentUser {

  private SecurityCurrentUser() {}

  public static KidsKlubUserDetails requirePrincipal() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !(auth.getPrincipal() instanceof KidsKlubUserDetails details)) {
      throw new IllegalStateException("Not authenticated");
    }
    return details;
  }

  public static UUID publicId() {
    return requirePrincipal().publicId();
  }

  public static String username() {
    return requirePrincipal().getUsername();
  }
}