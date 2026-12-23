package org.manazeak.manazeak.controller.rest.library.track;

import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.daos.track.TrackDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.entity.track.Track;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link TrackRestController}.
 */
class TrackRestControllerTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private TrackDAO trackDAO;

    /**
     * Creates a track in the database.
     */
    private Track createTrack() {
        Track track = new Track();
        track.setTitle("Test Track");
        track.setLocation("/library/test/track.flac");
        track.setIsMp3(false);
        track.setDuration(180.0);
        track.setDiscNumber(1);
        track.setTrackNumber(1);
        return trackDAO.save(track);
    }

    /**
     * Test getting the play token with PLAY privilege.
     */
    @Test
    void getPlayTokenTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.PLAY);

        mockMvc.perform(get("/play-token/"))
                .andExpect(status().isOk());
    }

    /**
     * Test getting the play token without PLAY privilege is rejected.
     */
    @Test
    void getPlayTokenWithoutPrivilegeTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user); // No privileges

        mockMvc.perform(get("/play-token/"))
                .andExpect(status().isInternalServerError());
    }

    /**
     * Test getting tracks in album queue with PLAY privilege.
     */
    @Test
    void getAlbumQueueTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.PLAY);

        mockMvc.perform(get("/album/{artistId}/queue", 1L))
                .andExpect(status().isOk());
    }

    /**
     * Test regenerating a moodbar with RLPV privilege.
     */
    @Test
    void regenerateMoodbarTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.RLPV);
        Track track = createTrack();

        mockMvc.perform(get("/regenerate-mood/{trackId}/", track.getTrackId()))
                .andExpect(status().isOk());
    }
}
