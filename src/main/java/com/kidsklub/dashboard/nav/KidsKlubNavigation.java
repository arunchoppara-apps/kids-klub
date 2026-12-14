package com.kidsklub.dashboard.nav;

import com.admintheme.nimbus.nav.NavItem;
import com.admintheme.nimbus.nav.NavSection;
import com.admintheme.nimbus.nav.NavigationRegistry;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.service.KidsKlubUserDetails;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class KidsKlubNavigation implements NavigationRegistry {

  @Override
  public List<NavSection> sections() {
    List<NavSection> sections = new ArrayList<>();
    sections.add(NavSection.of(null, NavItem.link("dashboard", "Dashboard", "speedometer2", "/")));

  if (hasAnyRole(Role.ADMIN, Role.CONTENT_MANAGER, Role.VIEWER)) {
    List<NavItem> catalogItems = new ArrayList<>();
    if (hasAnyRole(Role.ADMIN, Role.CONTENT_MANAGER)) {
      catalogItems.add(NavItem.link("categories", "Categories", "diagram-3", "/categories"));
    }
    catalogItems.add(NavItem.link("topics", "Topics", "lightbulb", "/topics"));
    catalogItems.add(NavItem.link("jobs", "Jobs", "cpu", "/jobs"));
    sections.add(NavSection.of("Catalog", catalogItems.toArray(NavItem[]::new)));
  }

    if (hasAnyRole(Role.ADMIN)) {
      sections.add(
          NavSection.of(
              "Settings",
              NavItem.link("settings-general", "General", "sliders", "/settings"),
              NavItem.link("settings-flags", "Feature flags", "toggles", "/settings/flags"),
              NavItem.link("settings-users", "Users", "people", "/settings/users"),
              NavItem.link("settings-audit", "Audit log", "journal-text", "/settings/audit")));
    }
    return List.copyOf(sections);
  }

  private static boolean hasAnyRole(Role... roles) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !(auth.getPrincipal() instanceof KidsKlubUserDetails details)) {
      return false;
    }
    for (Role role : roles) {
      if (details.roles().contains(role)) {
        return true;
      }
    }
    return false;
  }
}