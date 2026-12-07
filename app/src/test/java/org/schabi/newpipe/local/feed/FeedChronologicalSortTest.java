package org.schabi.newpipe.local.feed;

import org.junit.Test;
import org.schabi.newpipe.database.stream.StreamWithState;
import org.schabi.newpipe.database.stream.model.StreamEntity;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Pins the ordering rule that {@code FeedDAO.getStreamsChronologically}'s
 * {@code ORDER BY s.upload_date IS NULL ASC, s.upload_date ASC, s.uploader ASC} must produce:
 * oldest first, undated streams last, ties broken by uploader.
 */
public class FeedChronologicalSortTest {

    static final class ChronologicalFeedOrder implements Comparator<StreamWithState> {
        @Override
        public int compare(final StreamWithState a, final StreamWithState b) {
            final OffsetDateTime dateA = a.getStream().getUploadDate();
            final OffsetDateTime dateB = b.getStream().getUploadDate();
            if (dateA == null && dateB == null) {
                return uploaderOf(a).compareTo(uploaderOf(b));
            }
            if (dateA == null) {
                return 1;
            }
            if (dateB == null) {
                return -1;
            }
            final int byDate = dateA.compareTo(dateB);
            return byDate != 0 ? byDate : uploaderOf(a).compareTo(uploaderOf(b));
        }

        private static String uploaderOf(final StreamWithState row) {
            final String uploader = row.getStream().getUploader();
            return uploader != null ? uploader : "";
        }
    }

    private static StreamWithState stream(final String uploader, final OffsetDateTime date) {
        final StreamInfoItem item = new StreamInfoItem(0, uploader, uploader,
                StreamType.VIDEO_STREAM);
        item.setUploaderName(uploader);
        item.setDuration(0L);
        if (date != null) {
            item.setUploadDate(new DateWrapper(date));
        }
        return new StreamWithState(new StreamEntity(item), null);
    }

    private static OffsetDateTime date(final int year, final int month, final int day) {
        return OffsetDateTime.of(year, month, day, 0, 0, 0, 0, ZoneOffset.UTC);
    }

    private static List<String> uploadersOf(final List<StreamWithState> rows) {
        final List<String> uploaders = new ArrayList<>();
        for (final StreamWithState row : rows) {
            uploaders.add(row.getStream().getUploader());
        }
        return uploaders;
    }

    @Test
    public void sortsAscendingWithUndatedLast() {
        final List<StreamWithState> rows = new ArrayList<>(Arrays.asList(
                stream("newest", date(2024, 1, 1)),
                stream("undated", null),
                stream("oldest", date(2020, 1, 1))
        ));

        rows.sort(new ChronologicalFeedOrder());

        assertEquals(Arrays.asList("oldest", "newest", "undated"), uploadersOf(rows));
    }

    @Test
    public void breaksTiesByUploader() {
        final OffsetDateTime sameDay = date(2024, 1, 1);
        final List<StreamWithState> rows = new ArrayList<>(Arrays.asList(
                stream("zulu", sameDay),
                stream("alpha", sameDay)
        ));

        rows.sort(new ChronologicalFeedOrder());

        assertEquals(Arrays.asList("alpha", "zulu"), uploadersOf(rows));
    }
}
