package com.jobSifarish.security.annotation.finance;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Grants access to financial operations (escrow, payouts, commission configurations, refunds).
 * Permitted for System Administrators and users with the FINANCE role.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@PreAuthorize("hasAnyRole(T(com.jobSifarish.security.role.Role).ADMIN.name(), T(com.jobSifarish.security.role.Role).FINANCE.name())")
public @interface IsFinance {
}
