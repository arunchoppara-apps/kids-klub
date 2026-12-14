package com.kidsklub.security.config;

import com.kidsklub.security.web.LoginAuthenticationFailureHandler;
import com.kidsklub.security.web.LoginAuthenticationSuccessHandler;
import com.kidsklub.security.web.LoginPreAuthenticationFilter;
import com.kidsklub.security.service.LoginAttemptService;
import com.kidsklub.security.filter.LoginAllowedCidrFilter;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({SecurityProperties.class, BootstrapProperties.class})
public class SecurityConfig {

  private static final String CSP =
      "default-src 'self'; img-src 'self' data: https://*.digitaloceanspaces.com; "
          + "media-src 'self' https://*.digitaloceanspaces.com; script-src 'self'; "
          + "style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; "
          + "frame-ancestors 'none'";

  @Bean
  HttpSessionEventPublisher httpSessionEventPublisher() {
    return new HttpSessionEventPublisher();
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      LoginAttemptService loginAttempts,
      LoginAuthenticationSuccessHandler successHandler,
      LoginAuthenticationFailureHandler failureHandler,
      Environment environment,
      SecurityProperties securityProperties)
      throws Exception {
    boolean prod = environment.acceptsProfiles(Profiles.of("prod"));
    boolean localH2 = environment.acceptsProfiles(Profiles.of("local"));

    http.authorizeHttpRequests(auth -> {
      auth.requestMatchers(PathRequest.toStaticResources().atCommonLocations()).permitAll();
      auth.requestMatchers("/nimbus/**").permitAll();
      auth.requestMatchers("/login", "/error/**").permitAll();
      auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
      auth.requestMatchers("/actuator/**").hasRole("ADMIN");
      if (localH2) {
        auth.requestMatchers("/h2-console/**").hasRole("ADMIN");
      }
      auth.requestMatchers("/settings/**").hasRole("ADMIN");
      auth.requestMatchers("/categories/**").hasAnyRole("ADMIN", "CONTENT_MANAGER");
      auth.requestMatchers("/topics/import", "/topics/import/**").hasAnyRole("ADMIN", "CONTENT_MANAGER");
      auth.requestMatchers(HttpMethod.GET, "/topics/**").hasAnyRole("ADMIN", "CONTENT_MANAGER", "VIEWER");
      auth.requestMatchers("/topics/**").hasAnyRole("ADMIN", "CONTENT_MANAGER");
      auth.requestMatchers(HttpMethod.GET, "/jobs/**").hasAnyRole("ADMIN", "CONTENT_MANAGER", "VIEWER");
      auth.requestMatchers("/jobs/**").hasAnyRole("ADMIN", "CONTENT_MANAGER");
      auth.requestMatchers(HttpMethod.GET, "/analytics").authenticated();
      auth.requestMatchers("/account/**").authenticated();
      auth.anyRequest().authenticated();
    });

    http.formLogin(form -> form.loginPage("/login").permitAll().successHandler(successHandler)
        .failureHandler(failureHandler));
    http.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout").permitAll());
    http.csrf(csrf -> {
      if (localH2) {
        csrf.ignoringRequestMatchers("/h2-console/**");
      }
    });
    http.sessionManagement(session -> session
        .sessionFixation(fix -> fix.migrateSession())
        .maximumSessions(3));

    http.headers(headers -> {
      headers.contentSecurityPolicy(csp -> csp.policyDirectives(CSP));
      headers.frameOptions(frame -> {
        if (localH2) {
          frame.sameOrigin();
        } else {
          frame.deny();
        }
      });
      headers.referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN));
      if (prod) {
        headers.httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000));
      }
    });

    if (!securityProperties.loginAllowedCidrs().isEmpty()) {
      http.addFilterBefore(new LoginAllowedCidrFilter(securityProperties.loginAllowedCidrs()),
          UsernamePasswordAuthenticationFilter.class);
    }
    http.addFilterBefore(new LoginPreAuthenticationFilter(loginAttempts), UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }
}