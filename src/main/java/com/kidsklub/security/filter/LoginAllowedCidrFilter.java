package com.kidsklub.security.filter;

import com.kidsklub.security.web.ClientIpResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class LoginAllowedCidrFilter extends OncePerRequestFilter {

  private final List<String> allowedCidrs;
  private final AntPathRequestMatcher loginPost = new AntPathRequestMatcher("/login", "POST");

  public LoginAllowedCidrFilter(List<String> allowedCidrs) {
    this.allowedCidrs = allowedCidrs;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!loginPost.matches(request) || allowedCidrs.isEmpty()) {
      filterChain.doFilter(request, response);
      return;
    }
  String ip = ClientIpResolver.resolve(request);
    if (matchesAny(ip)) {
      filterChain.doFilter(request, response);
      return;
    }
    response.sendError(HttpServletResponse.SC_FORBIDDEN);
  }

  private boolean matchesAny(String ip) {
    try {
      byte[] address = InetAddress.getByName(ip).getAddress();
      for (String cidr : allowedCidrs) {
        if (CidrMatcher.matches(cidr, address)) {
          return true;
        }
      }
      return false;
    } catch (Exception ex) {
      return false;
    }
  }

  private static final class CidrMatcher {
    private CidrMatcher() {}

    static boolean matches(String cidr, byte[] address) {
      String[] parts = cidr.split("/");
      if (parts.length != 2) {
        return false;
      }
      try {
        byte[] network = InetAddress.getByName(parts[0]).getAddress();
        int prefix = Integer.parseInt(parts[1]);
        if (network.length != address.length) {
          return false;
        }
        int fullBytes = prefix / 8;
        int remainingBits = prefix % 8;
        for (int i = 0; i < fullBytes; i++) {
          if (network[i] != address[i]) {
            return false;
          }
        }
        if (remainingBits == 0) {
          return true;
        }
        int mask = 0xFF << (8 - remainingBits);
        return (network[fullBytes] & mask) == (address[fullBytes] & mask);
      } catch (Exception ex) {
        return false;
      }
    }
  }
}