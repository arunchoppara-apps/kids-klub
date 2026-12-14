package com.kidsklub.security.service;

import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.Role;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class KidsKlubUserDetails implements UserDetails {

  private final UUID publicId;
  private final String username;
  private final String passwordHash;
  private final boolean enabled;
  private final Set<Role> roles;

  public KidsKlubUserDetails(AppUser user) {
    this.publicId = user.getPublicId();
    this.username = user.getUsername();
    this.passwordHash = user.getPasswordHash();
    this.enabled = user.isEnabled();
    this.roles =
        user.getRoles().stream().map(r -> r.getRole()).collect(Collectors.toUnmodifiableSet());
  }

  public UUID publicId() {
    return publicId;
  }

  public Set<Role> roles() {
    return roles;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return roles.stream()
        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
        .collect(Collectors.toUnmodifiableSet());
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return username;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }
}