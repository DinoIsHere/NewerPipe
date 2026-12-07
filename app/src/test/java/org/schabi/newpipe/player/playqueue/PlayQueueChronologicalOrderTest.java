package org.schabi.newpipe.player.playqueue;

import org.junit.Test;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayQueueChronologicalOrderTest {

    private static PlayQueueItem makeItem(final String url, final OffsetDateTime date) {
        final StreamInfoItem infoItem = new StreamInfoItem(0, url, url, StreamType.VIDEO_STREAM);
        if (date != null) {
            infoItem.setUploadDate(new DateWrapper(date));
        }
        return new PlayQueueItem(infoItem);
    }

    private static OffsetDateTime date(final int year, final int month, final int day) {
        return OffsetDateTime.of(year, month, day, 0, 0, 0, 0, ZoneOffset.UTC);
    }

    private static List<String> urlsOf(final List<PlayQueueItem> items) {
        final List<String> urls = new ArrayList<>();
        for (final PlayQueueItem item : items) {
            urls.add(item.getUrl());
        }
        return urls;
    }

    @Test
    public void comparatorSortsAscendingByUploadDate() {
        final List<PlayQueueItem> items = new ArrayList<>(Arrays.asList(
                makeItem("newest", date(2024, 6, 1)),
                makeItem("oldest", date(2020, 1, 1)),
                makeItem("middle", date(2022, 1, 1))
        ));

        items.sort(PlayQueue.uploadDateComparator());

        assertEquals(Arrays.asList("oldest", "middle", "newest"), urlsOf(items));
    }

    @Test
    public void comparatorSortsUndatedItemsLast() {
        final List<PlayQueueItem> items = new ArrayList<>(Arrays.asList(
                makeItem("undated", null),
                makeItem("newest", date(2024, 6, 1)),
                makeItem("oldest", date(2020, 1, 1))
        ));

        items.sort(PlayQueue.uploadDateComparator());

        assertEquals(Arrays.asList("oldest", "newest", "undated"), urlsOf(items));
    }

    @Test
    public void comparatorIsDeterministicForEqualDates() {
        final OffsetDateTime sameDay = date(2024, 6, 1);
        final List<PlayQueueItem> items = new ArrayList<>(Arrays.asList(
                makeItem("bravo", sameDay),
                makeItem("alpha", sameDay)
        ));

        items.sort(PlayQueue.uploadDateComparator());

        assertEquals(Arrays.asList("alpha", "bravo"), urlsOf(items));
    }

    @Test
    public void constructorKeepsGivenOrderWhenReversed() {
        final List<PlayQueueItem> items = Arrays.asList(
                makeItem("first", date(2020, 1, 1)),
                makeItem("second", date(2021, 1, 1)),
                makeItem("third", date(2022, 1, 1))
        );

        final PlayQueue queue = PlayQueueTest.makePlayQueue(1, new ArrayList<>(items), true);

        assertEquals(Arrays.asList("first", "second", "third"), urlsOf(queue.getStreams()));
        assertTrue(queue.isReversed());
        assertEquals("second", queue.getItem().getUrl());
        assertEquals(1, queue.getIndex());
    }

    @Test
    public void constructorKeepsGivenOrderWhenNotReversed() {
        final List<PlayQueueItem> items = Arrays.asList(
                makeItem("first", date(2022, 1, 1)),
                makeItem("second", date(2021, 1, 1))
        );

        final PlayQueue queue = PlayQueueTest.makePlayQueue(0, new ArrayList<>(items), false);

        assertEquals(Arrays.asList("first", "second"), urlsOf(queue.getStreams()));
        assertFalse(queue.isReversed());
        assertEquals(0, queue.getIndex());
    }

    @Test
    public void reverseTogglesModeAndKeepsCurrentItem() {
        final List<PlayQueueItem> items = new ArrayList<>(Arrays.asList(
                makeItem("first", date(2020, 1, 1)),
                makeItem("second", date(2021, 1, 1)),
                makeItem("third", date(2022, 1, 1))
        ));
        final PlayQueue queue = PlayQueueTest.makePlayQueue(0, items, true);

        queue.reverse();

        assertEquals(Arrays.asList("third", "second", "first"), urlsOf(queue.getStreams()));
        assertEquals("first", queue.getItem().getUrl());
        assertEquals(2, queue.getIndex());
        assertFalse(queue.isReversed());
    }

    @Test
    public void reverseKeepsHistorySoPreviousStillWorks() {
        final List<PlayQueueItem> items = new ArrayList<>(Arrays.asList(
                makeItem("first", date(2020, 1, 1)),
                makeItem("second", date(2021, 1, 1))
        ));
        final PlayQueue queue = PlayQueueTest.makePlayQueue(0, items, false);
        queue.setIndex(1);
        assertEquals("second", queue.getItem().getUrl());

        queue.reverse();

        assertEquals("second", queue.getItem().getUrl());
        assertTrue(queue.previous());
        assertEquals("first", queue.getItem().getUrl());
    }
}
