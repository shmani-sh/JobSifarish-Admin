package com.jobSifarish.security.annotation.admin;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Grants access to any active internal employee role (ADMIN, FINANCE, OPERATIONS, SUPPORT, or COMPLIANCE)
 * for shared self-service endpoints such as logout, change-password, self-profile, and dashboard overview.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@PreAuthorize("hasAnyRole(T(com.jobSifarish.security.role.Role).ADMIN.name(), T(com.jobSifarish.security.role.Role).FINANCE.name(), T(com.jobSifarish.security.role.Role).OPERATIONS.name(), T(com.jobSifarish.security.role.Role).SUPPORT.name(), T(com.jobSifarish.security.role.Role).COMPLIANCE.name())")
public @interface IsAnyStaff {
}
