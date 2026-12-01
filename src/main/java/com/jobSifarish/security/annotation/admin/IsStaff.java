package com.jobSifarish.security.annotation.admin;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Grants access to general administrative staff (ADMIN or MODERATOR).
 * In the future, additional staff roles (e.g. SUPPORT, COMPLIANCE) can be included here
 * without requiring modifications to individual controller endpoints.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@PreAuthorize("hasAnyRole(T(com.jobSifarish.security.role.Role).ADMIN.name(), T(com.jobSifarish.security.role.Role).MODERATOR.name())")
public @interface IsStaff {
}
