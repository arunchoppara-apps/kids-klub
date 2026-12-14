package com.kidsklub.audit.web;

import com.kidsklub.shared.audit.AuditApi;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/settings/audit")
public class AuditLogController {

  private final AuditApi auditApi;

  public AuditLogController(AuditApi auditApi) {
    this.auditApi = auditApi;
  }

  @GetMapping
  public String list(
      @RequestParam(required = false) String actor,
      @RequestParam(required = false) String action,
      @RequestParam(required = false) String entityType,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "0") int page,
      Model model) {
    Instant fromInstant = from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC);
    Instant toInstant = to == null ? null : to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    var results =
        auditApi.search(actor, action, entityType, fromInstant, toInstant, PageRequest.of(page, 25));
    model.addAttribute("pageTitle", "Audit log");
    model.addAttribute("events", results);
    model.addAttribute("actor", actor);
    model.addAttribute("action", action);
    model.addAttribute("entityType", entityType);
    model.addAttribute("from", from);
    model.addAttribute("to", to);
    return "settings/audit";
  }
}