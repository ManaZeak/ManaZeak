package org.manazeak.manazeak.controller.fragment.ui.scene.menupage;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.configuration.security.Security;
import org.manazeak.manazeak.configuration.security.SecurityUtil;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.controller.fragment.FragmentController;
import org.manazeak.manazeak.controller.page.ui.UiFragmentEnum;
import org.manazeak.manazeak.entity.dto.library.scan.ScanStatusDto;
import org.manazeak.manazeak.service.library.LibraryScanStatusService;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Allows to display the main page to the users.
 */
@FragmentController
@RequiredArgsConstructor
public class MenuPageController {

    private final LibraryScanStatusService libraryScanStatusService;

    /**
     * Prepares the menu and the current scan progress. Only administrators see the last failure.
     *
     * @param model attributes used to render the menu
     * @return the menu page fragment
     */
    @Security(PrivilegeEnum.PLAY)
    @GetMapping("/menupage/")
    public String getMenuPage(Model model) {
        // The same privilege controls the administration button and the failure message.
        boolean isAdmin = SecurityUtil.currentUserHasPrivilege(PrivilegeEnum.ADMV);
        model.addAttribute("isAdmin", isAdmin);
        // Show progress while a scan runs and omit the step counter for a terminal failure.
        ScanStatusDto status = libraryScanStatusService.getLibraryScanStatus();
        if (status != null) {
            boolean failed = ScanStepEnum.FAILED.getStepId().equals(status.stepNumber());
            if (!failed || isAdmin) {
                model.addAttribute("scanStatus", status);
            }
            if (!failed) {
                model.addAttribute("currentStep", ScanStepEnum.progress(status.stepNumber()));
                model.addAttribute("totalSteps", ScanStepEnum.TOTAL_STEPS);
            }
        }
        return UiFragmentEnum.MENU_PAGE.getPage();
    }
}
