package com.jobSifarish.dao.projection;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Typed row of a "count per id" query ({@code select x.id as entityId, count(...) as total ... group by x.id}).
 * Replaces {@code Object[]} rows and their index/cast juggling.
 */
public interface IdCount {

    Long getEntityId();

    Long getTotal();

    /** id -> count, for looking up the counts of one page of rows. */
    static Map<Long, Long> toMap(Collection<? extends IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getEntityId, IdCount::getTotal, Long::sum));
    }
}
