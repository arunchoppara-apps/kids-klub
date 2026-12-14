package com.kidsklub.security.service;

import com.kidsklub.security.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JpaUserDetailsService implements UserDetailsService {

  private final AppUserRepository users;
  private final Clock clock;

  public JpaUserDetailsService(AppUserRepository users, Clock clock) {
    this.users = users;
    this.clock = clock;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    var user =
        users
            .findByUsernameIgnoreCase(username)
            .orElseThrow(() -> new UsernameNotFoundException("Not found"));
    Instant lockedUntil = user.getLockedUntil();
    if (lockedUntil != null && lockedUntil.isAfter(clock.instant())) {
      throw new BadCredentialsException("Invalid credentials");
    }
    if (!user.isEnabled()) {
      throw new BadCredentialsException("Invalid credentials");
    }
    return new KidsKlubUserDetails(user);
  }
}