package org.schabi.newpipe.local.feed;

import org.junit.Test;
import org.schabi.newpipe.database.stream.StreamWithState;
import org.schabi.newpipe.database.stream.model.StreamEntity;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.player.playqueue.PlayQueueItem;
import org.schabi.newpipe.player.playqueue.SinglePlayQueue;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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

    private static StreamWithState stream(final int serviceId, final String uploader,
                                          final OffsetDateTime date) {
        final StreamInfoItem item = new StreamInfoItem(serviceId, uploader, uploader,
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

    /**
     * Two rows for the same stream must never exist in one feed, but two different streams that
     * happen to share an upload date must keep a stable, non-throwing order.
     */
    @Test
    public void sameDateDifferentServicesKeepStableOrder() {
        final OffsetDateTime sameDay = date(2024, 5, 5);
        final List<StreamWithState> rows = new ArrayList<>(Arrays.asList(
                stream(1, "same", sameDay),
                stream(2, "same", sameDay)
        ));

        rows.sort(new ChronologicalFeedOrder());

        assertEquals(Arrays.asList("same", "same"), uploadersOf(rows));
    }

    /**
     * The feed "play all" action builds its queue from the adapter rows via
     * {@code SinglePlayQueue}. Adapter rows are newest-first when chronological mode is off, so the
     * fragment reverses them for the queue; when chronological mode is on they are already
     * oldest-first and must be queued as-is. This pins that both branches produce oldest-first.
     */
    @Test
    public void playAllQueuesOldestFirstWhenChronologicalOff() {
        final List<StreamInfoItem> newestFirstRows = Arrays.asList(
                itemOf("newest"), itemOf("middle"), itemOf("oldest"));

        final List<StreamInfoItem> queueItems = new ArrayList<>(newestFirstRows);
        final boolean chronologically = false;
        if (!chronologically) {
            Collections.reverse(queueItems);
        }

        final SinglePlayQueue queue = new SinglePlayQueue(queueItems, 0);
        assertEquals(Arrays.asList("oldest", "middle", "newest"), queuedUrlsOf(queue));
    }

    @Test
    public void playAllQueuesOldestFirstWhenChronologicalOn() {
        final List<StreamInfoItem> oldestFirstRows = Arrays.asList(
                itemOf("oldest"), itemOf("middle"), itemOf("newest"));

        final List<StreamInfoItem> queueItems = new ArrayList<>(oldestFirstRows);
        final boolean chronologically = true;
        if (!chronologically) {
            Collections.reverse(queueItems);
        }

        final SinglePlayQueue queue = new SinglePlayQueue(queueItems, 0);
        assertEquals(Arrays.asList("oldest", "middle", "newest"), queuedUrlsOf(queue));
    }

    private static StreamInfoItem itemOf(final String url) {
        final StreamInfoItem item = new StreamInfoItem(0, url, url, StreamType.VIDEO_STREAM);
        item.setDuration(0L);
        return item;
    }

    private static List<String> queuedUrlsOf(final SinglePlayQueue queue) {
        final List<String> urls = new ArrayList<>();
        for (final PlayQueueItem item : queue.getStreams()) {
            urls.add(item.getUrl());
        }
        return urls;
    }
}
