package com.kidsklub.shared.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Constraint(validatedBy = NodeRolesValidator.class)
public @interface ValidNodeRoles {

    String message() default "must be a comma-separated list of web and/or worker";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}