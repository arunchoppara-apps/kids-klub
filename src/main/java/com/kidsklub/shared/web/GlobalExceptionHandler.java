package com.kidsklub.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.NoHandlerFoundException;

@ControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(NoHandlerFoundException.class)
  @ResponseStatus(HttpStatus.NOT_FOUND)
  public String notFound(NoHandlerFoundException ex, Model model, HttpServletRequest request) {
    return errorModel(model, request, "404", "Page not found");
  }

  @ExceptionHandler(IllegalArgumentException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public String badRequest(IllegalArgumentException ex, Model model, HttpServletRequest request) {
    model.addAttribute("errorMessage", ex.getMessage());
    return errorModel(model, request, "500", "Request could not be processed");
  }

  @ExceptionHandler(Exception.class)
  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
  public String serverError(Exception ex, Model model, HttpServletRequest request) {
    return errorModel(model, request, "500", "Something went wrong");
  }

  @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public String forbidden(
      org.springframework.security.access.AccessDeniedException ex,
      Model model,
      HttpServletRequest request) {
    return errorModel(model, request, "403", "Access denied");
  }

  private String errorModel(Model model, HttpServletRequest request, String view, String title) {
    model.addAttribute("pageTitle", title);
    model.addAttribute("errorReference", UUID.randomUUID().toString());
    model.addAttribute("requestPath", request.getRequestURI());
    return "error/" + view;
  }
}