package org.manazeak.manazeak.manager.library.integration.track;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.daos.library.integration.track.TrackIntegrationDAO;
import org.manazeak.manazeak.entity.dto.library.integration.track.TrackIntegrationDto;
import org.manazeak.manazeak.entity.track.Track;
import org.manazeak.manazeak.util.database.PkIdProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Allows to insert the scanned tracks into the database.
 */
@Component
@RequiredArgsConstructor
public class TrackIntegrationManager {

    private final TrackIntegrationDAO trackIntegrationDao;


    /**
     * Merge the list of tracks into the database.
     *
     * @param tracks The list of the tracks to be merged in the database.
     */
    public void mergeTracksIntoDatabase(List<TrackIntegrationDto> tracks) {
        List<Long> existing = new ArrayList<>();
        for (TrackIntegrationDto track : tracks) {
            if (track.getTrackId() == null) {
                track.setTrackId(PkIdProvider.singleton().getNewPkId(Track.class));
            } else {
                existing.add(track.getTrackId());
            }
        }
        trackIntegrationDao.mergeTracks(tracks);
        trackIntegrationDao.deleteTracksAssociation(existing);
        trackIntegrationDao.associateTracksToElements(tracks);
    }
}
