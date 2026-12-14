package com.kidsklub.security.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.security.service.LoginAttemptService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginAuthenticationFailureHandler extends SimpleUrlAuthenticationFailureHandler {

  private final LoginAttemptService loginAttempts;
  private final AuditApi auditApi;
  private final ObjectMapper objectMapper;

  public LoginAuthenticationFailureHandler(
      LoginAttemptService loginAttempts, AuditApi auditApi, ObjectMapper objectMapper) {
    super("/login?error");
    this.loginAttempts = loginAttempts;
    this.auditApi = auditApi;
    this.objectMapper = objectMapper;
    setUseForward(false);
  }

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException exception)
      throws IOException, ServletException {
    String username = request.getParameter("username");
    String ip = ClientIpResolver.resolve(request);
    boolean locked = loginAttempts.recordFailure(username, ip);
    auditApi.loginFailure(username, ClientIpResolver.maskForAudit(ip));
    if (locked) {
      auditApi.loginLockout(username, ClientIpResolver.maskForAudit(ip));
    }

    if (wantsJson(request)) {
      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      objectMapper.writeValue(
          response.getOutputStream(), Map.of("message", LoginPreAuthenticationFilter.GENERIC_MESSAGE));
      return;
    }
    super.onAuthenticationFailure(request, response, exception);
  }

  private static boolean wantsJson(HttpServletRequest request) {
    String accept = request.getHeader("Accept");
    return accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE);
  }
}