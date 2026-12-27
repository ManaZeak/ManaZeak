package org.manazeak.manazeak.daos.computation;

import org.manazeak.manazeak.entity.computation.ScanStatus;
import org.manazeak.manazeak.entity.dto.library.scan.ScanStatusDto;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

/**
 * Data Access Object for ScanStatus using Spring CrudRepository interface
 * <p>
 * This file has been automatically generated
 */
public interface ScanStatusDAO extends CrudRepository<ScanStatus, Long> {

    /**
     * Get the active scan status.
     *
     * @return The scan status if there is one active.
     */
    Optional<ScanStatus> findScanStatusByIsActiveIsTrue();

    /**
     * Finds the active scan or the latest failure until another scan starts.
     *
     * @param failedStep database ID of the failure status
     * @return the status to display, or {@code null} if there is no reportable scan
     */
    @Query("""
            select new org.manazeak.manazeak.entity.dto.library.scan.ScanStatusDto(
                step.code,
                step.scanStepId,
                st.startTime
            ) from ScanStatus st
            join st.scanStep step
            where st.isActive or (step.scanStepId = :failedStep
                and st.startTime = (select max(s.startTime) from ScanStatus s))
            order by st.isActive desc, st.startTime desc
            limit 1
            """)
    ScanStatusDto getCurrentScanStatus(Long failedStep);

}
// STOP GENERATION -> Comment used to prevent generator from generate the file again, DO NOT REMOVE IT