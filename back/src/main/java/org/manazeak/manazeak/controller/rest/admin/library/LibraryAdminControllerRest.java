package org.manazeak.manazeak.controller.rest.admin.library;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.configuration.security.Security;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.entity.dto.kommunicator.KommunicatorDto;
import org.manazeak.manazeak.service.library.LibraryScanService;
import org.manazeak.manazeak.service.library.moodbar.MoodbarGenerationService;
import org.manazeak.manazeak.service.library.thumb.ThumbnailService;
import org.manazeak.manazeak.service.message.KommunicatorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Interacts with the library.
 */
@RestController
@RequiredArgsConstructor
public class LibraryAdminControllerRest {

    private final KommunicatorService kommunicatorService;

    private final LibraryScanService libraryScanService;

    private final ThumbnailService thumbnailService;

    private final MoodbarGenerationService moodbarGenerationService;

    /**
     * Starts the same incremental synchronization for both scan and rescan requests.
     *
     * @return an acknowledgement that the asynchronous scan was requested
     */
    @Security(PrivilegeEnum.ADMV)
    @GetMapping({"admin/library/scan/", "admin/library/rescan/"})
    public KommunicatorDto launchLibraryScan() {
        // The menu reports progress and any failure after this request returns.
        libraryScanService.scanLibrary();
        return kommunicatorService.buildSuccessKom("admin.library.scan.success.title", "admin.library.scan.success.message");
    }

    /**
     * Remove and generate the thumbnails of the resources of the application.
     *
     * @return A success message.
     */
    @Security(PrivilegeEnum.ADMV)
    @GetMapping("admin/library/regenThumbs/")
    public KommunicatorDto launchThumbRegeneration() {
        // Launching the thumbnails' generation, this is async; the response will be sent directly.
        thumbnailService.regenerateThumbs();
        return kommunicatorService.buildSuccessKom("admin.library.cover.rescan.success.title", "admin.library.cover.rescan.success.message");
    }

    @Security(PrivilegeEnum.ADMV)
    @GetMapping("admin/library/genMoods/")
    public KommunicatorDto launchMoodbarGeneration() {
        // Checking if the moodbar generation can be launched.
        moodbarGenerationService.checkMoodbarLaunchCondition();
        // Launching the moodbars generation, this is async; the response will be sent directly.
        moodbarGenerationService.launchMoodbarGenThread();
        return kommunicatorService.buildSuccessKom("admin.library.moodbar.gen.success.title", "admin.library.moodbar.gen.success.message");
    }

    @Security(PrivilegeEnum.ADMV)
    @GetMapping("admin/library/regenMoodImage/")
    public KommunicatorDto launchMoodbarImageRegen() {
        // Checking if the moodbar generation can be launched.
        moodbarGenerationService.checkMoodbarLaunchCondition();
        // Launching the moodbars generation, this is async; the response will be sent directly.
        moodbarGenerationService.launchMoodbarImageRegenThread();
        return kommunicatorService.buildSuccessKom("admin.library.moodbar.gen.success.title", "admin.library.moodbar.gen.success.message");
    }
}
