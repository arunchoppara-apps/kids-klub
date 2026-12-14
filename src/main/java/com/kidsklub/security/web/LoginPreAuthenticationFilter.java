package com.kidsklub.security.web;

import com.kidsklub.security.service.LoginAttemptService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class LoginPreAuthenticationFilter extends OncePerRequestFilter {

  static final String GENERIC_MESSAGE = "Invalid username or password.";
  static final String RATE_LIMIT_MESSAGE = "Too many login attempts. Please try again later.";

  private final LoginAttemptService loginAttempts;
  private final RequestMatcher loginPost = new AntPathRequestMatcher("/login", "POST");

  public LoginPreAuthenticationFilter(LoginAttemptService loginAttempts) {
    this.loginAttempts = loginAttempts;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!loginPost.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    String ip = ClientIpResolver.resolve(request);
    if (loginAttempts.isIpRateLimited(ip)) {
      respondTooManyAttempts(request, response);
      return;
    }
    loginAttempts.recordIpAttempt(ip);
    String username = request.getParameter("username");
    loginAttempts.applyProgressiveDelay(username);
    filterChain.doFilter(request, response);
  }

  private void respondTooManyAttempts(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    if (wantsJson(request)) {
      response.setStatus(429);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.getWriter().write("{\"message\":\"" + RATE_LIMIT_MESSAGE + "\"}");
      return;
    }
    request.getSession(true).setAttribute("loginError", RATE_LIMIT_MESSAGE);
    response.sendRedirect(request.getContextPath() + "/login?ratelimit");
  }

  private static boolean wantsJson(HttpServletRequest request) {
    String accept = request.getHeader("Accept");
    return accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE);
  }
}