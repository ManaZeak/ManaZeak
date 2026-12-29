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
 * Persists extracted tracks and their tag associations while preserving existing track IDs.
 */
@Component
@RequiredArgsConstructor
public class TrackIntegrationManager {

    private final TrackIntegrationDAO trackIntegrationDao;


    /**
     * Assigns IDs to new tracks and replaces the tag associations of edited tracks.
     * Playlist entries continue to reference the ID matched during the file scan.
     *
     * @param tracks extracted tracks with IDs already populated for known paths
     */
    public void mergeTracksIntoDatabase(List<TrackIntegrationDto> tracks) {
        // Only previously imported tracks can have old artist, genre or key links to clear.
        List<Long> existing = new ArrayList<>();
        for (TrackIntegrationDto track : tracks) {
            if (track.getTrackId() == null) {
                // Allocate an ID only when the scan found no match for this path.
                track.setFileInfo(track.getFileInfo().withTrackId(PkIdProvider.singleton().getNewPkId(Track.class)));
            } else {
                existing.add(track.getTrackId());
            }
        }
        // Persist the tracks before inserting links that reference their IDs.
        trackIntegrationDao.mergeTracks(tracks);
        // Replace tag links as a set so removed credits disappear as well.
        trackIntegrationDao.deleteTracksAssociation(existing);
        trackIntegrationDao.associateTracksToElements(tracks);
    }
}
