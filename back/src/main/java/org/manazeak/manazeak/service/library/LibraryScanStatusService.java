package org.manazeak.manazeak.service.library;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.annotations.TransactionalWithRollback;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.daos.computation.ScanStatusDAO;
import org.manazeak.manazeak.entity.dto.library.scan.ScanStatusDto;
import org.springframework.stereotype.Service;

@TransactionalWithRollback
@Service
@RequiredArgsConstructor
public class LibraryScanStatusService {

    private final ScanStatusDAO scanStatusDAO;

    /**
     * @return The active scan or the last failure until a new scan starts.
     */
    public ScanStatusDto getLibraryScanStatus() {
        return scanStatusDAO.getCurrentScanStatus(ScanStepEnum.FAILED.getStepId());
    }


}
