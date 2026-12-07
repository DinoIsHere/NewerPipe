package org.schabi.newpipe.player.playqueue;

import org.junit.Test;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

public class PlayQueueItemTest {

    public static final String URL = "MY_URL";

    @Test
    public void equalsMustNotBeOverloaded() {
        final PlayQueueItem a = PlayQueueTest.makeItemWithUrl(URL);
        final PlayQueueItem b = PlayQueueTest.makeItemWithUrl(URL);
        assertEquals(a, a);
        assertNotEquals(a, b); // they should compare different even if they have the same data
    }

    @Test
    public void uploadDateIsCarriedFromStreamInfoItem() {
        final StreamInfoItem item = new StreamInfoItem(0, "URL", "", StreamType.VIDEO_STREAM);
        item.setUploadDate(new DateWrapper(
                OffsetDateTime.of(2024, 3, 1, 12, 0, 0, 0, ZoneOffset.UTC)));

        final PlayQueueItem playQueueItem = new PlayQueueItem(item);

        assertEquals(item.getUploadDate().offsetDateTime(), playQueueItem.getUploadDate());
        assertEquals(2024, playQueueItem.getUploadDate().getYear());
    }

    @Test
    public void uploadDateIsNullWhenUnknown() {
        final StreamInfoItem item = new StreamInfoItem(0, "URL", "", StreamType.VIDEO_STREAM);

        assertNull(new PlayQueueItem(item).getUploadDate());
    }
}
