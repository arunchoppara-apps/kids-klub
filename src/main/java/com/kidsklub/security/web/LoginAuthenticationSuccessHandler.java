package com.kidsklub.security.web;

import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.security.service.KidsKlubUserDetails;
import com.kidsklub.security.service.LoginAttemptService;
import com.kidsklub.security.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginAuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

  private final LoginAttemptService loginAttempts;
  private final AuditApi auditApi;
  private final UserService userService;

  public LoginAuthenticationSuccessHandler(
      LoginAttemptService loginAttempts, AuditApi auditApi, UserService userService) {
    super("/");
    this.loginAttempts = loginAttempts;
    this.auditApi = auditApi;
    this.userService = userService;
    setAlwaysUseDefaultTargetUrl(true);
  }

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException, ServletException {
    String ip = ClientIpResolver.resolve(request);
    String username = authentication.getName();
    loginAttempts.clearOnSuccess(username, ip);
    if (authentication.getPrincipal() instanceof KidsKlubUserDetails details) {
      userService.recordLogin(details.publicId());
      auditApi.loginSuccess(username, ClientIpResolver.maskForAudit(ip), details.publicId());
    }
    super.onAuthenticationSuccess(request, response, authentication);
  }
}