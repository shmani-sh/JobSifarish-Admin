package com.jobSifarish.testimonial.dao;

import com.jobSifarish.testimonial.entity.PortalReviewDO;
import com.jobSifarish.testimonial.entity.ReviewEditStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PortalReviewDAO extends JpaRepository<PortalReviewDO, Long>, JpaSpecificationExecutor<PortalReviewDO> {

    /** Locks the row so staff actions and the author's own edit cannot overwrite each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PortalReviewDO r where r.reviewId = :id")
    Optional<PortalReviewDO> findByIdForUpdate(@Param("id") Long id);

    long countByEditStatus(ReviewEditStatus status);
}
