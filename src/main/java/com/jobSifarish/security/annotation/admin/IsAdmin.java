package com.jobSifarish.security.annotation.admin;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Secures an endpoint or class strictly to authenticated users with the ADMIN role.
 * Resolves type-safely via {@link com.jobSifarish.security.role.Role#ADMIN}.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@PreAuthorize("hasRole(T(com.jobSifarish.security.role.Role).ADMIN.name())")
public @interface IsAdmin {
}
