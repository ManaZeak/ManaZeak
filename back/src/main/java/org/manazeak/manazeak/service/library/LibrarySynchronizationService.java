package org.manazeak.manazeak.service.library;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.annotations.TransactionalWithRollback;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.springframework.stereotype.Service;

/**
 * Commits all catalogue changes together before thumbnail workers read them on other connections.
 */
@Service
@RequiredArgsConstructor
@TransactionalWithRollback
public class LibrarySynchronizationService {

    private final LibraryScanManager libraryScanManager;

    public boolean synchronizeLibrary(LibraryScanResultDto inventory) {
        return libraryScanManager.synchronizeLibrary(inventory);
    }
}
