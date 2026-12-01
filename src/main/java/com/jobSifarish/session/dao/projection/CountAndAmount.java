package com.jobSifarish.session.dao.projection;

/** A row count with the sum of an amount column. */
public interface CountAndAmount {

    Long getTotal();

    Number getAmount();
}
