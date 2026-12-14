package com.kidsklub.security.web;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIpResolver {

  private ClientIpResolver() {}

  public static String resolve(HttpServletRequest request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      return forwarded.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }

  public static String maskForAudit(String ip) {
    if (ip == null || ip.isBlank()) {
      return "unknown";
    }
    if (ip.contains(".")) {
      int lastDot = ip.lastIndexOf('.');
      return ip.substring(0, lastDot + 1) + "xxx";
    }
    if (ip.contains(":")) {
      return ip.substring(0, Math.min(ip.length(), 12)) + "…";
    }
    return "xxx";
  }
}