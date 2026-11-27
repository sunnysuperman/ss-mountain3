package com.sunnysuperman.mountain.evt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.sunnysuperman.mountain.db.MultiColumn;

class EvtTimeTest {
    @ParameterizedTest
    @CsvSource({ "0,1", "3,10", "8,60", "10,480" })
    void schedulesRetriesUsingTimestampArithmetic(int previousAttempts, long minutes) {
        SampleEvent event = Evt.of(SampleEvent.class);
        assertNotNull(event.getCreatedDate());
        assertEquals(event.getCreatedDate(), event.getUpdatedDate());
        assertEquals(event.getCreatedDate(), event.getScheduledTime());
        event.setTimes(previousAttempts);
        assertTrue(event.scheduleNext());
        assertEquals(previousAttempts + 1, event.getTimes());
        assertEquals(event.getUpdatedDate() + minutes * 60_000L, event.getScheduledTime());
    }

    @Test
    void supportsExplicitSchedulingAndSortableMillisecondColumns() {
        long scheduled = Instant.parse("2024-02-29T12:00:00Z").toEpochMilli();
        SampleEvent event = Evt.of(SampleEvent.class);
        assertTrue(event.scheduleNext(scheduled));
        assertEquals(scheduled, event.getScheduledTime());
        EvtScheduledTimeConverter converter = new EvtScheduledTimeConverter();
        MultiColumn columns = (MultiColumn) converter.convertToColumn(scheduled, null);
        assertEquals(scheduled, columns.getColumns().get("scheduled_time"));
        assertEquals(scheduled, converter.convertToField(columns.getColumns().get("scheduled_time"), Long.class, null));
    }

    public static class SampleEvent extends Evt {
        public SampleEvent() {
            super();
        }
    }
}
