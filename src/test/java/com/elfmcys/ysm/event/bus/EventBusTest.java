package com.elfmcys.ysm.event.bus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventBusTest {
    static class SampleEvent extends Event {
        private final String payload;

        SampleEvent(String payload) {
            this.payload = payload;
        }

        String payload() {
            return payload;
        }
    }

    static class OtherEvent extends Event {
    }

    @Cancelable
    static class CancelableEvent extends Event {
    }

    static class Recorder {
        private final List<String> received = new ArrayList<>();

        @SubscribeEvent
        public void onSample(SampleEvent event) {
            received.add(event.payload());
        }

        List<String> received() {
            return received;
        }
    }

    @Test
    void deliversOnlyMatchingEventTypes() {
        var bus = new EventBus("test");
        var recorder = new Recorder();
        bus.register(recorder);

        bus.post(new OtherEvent());
        bus.post(new SampleEvent("first"));

        assertEquals(List.of("first"), recorder.received());
    }

    @Test
    void stopsDispatchingAfterCancellation() {
        var bus = new EventBus("test");
        var calls = new ArrayList<String>();
        bus.register(new Object() {
            @SubscribeEvent
            public void first(CancelableEvent event) {
                calls.add("first");
                event.setCanceled(true);
            }

            @SubscribeEvent
            public void second(CancelableEvent event) {
                calls.add("second");
            }
        });

        var event = new CancelableEvent();
        assertTrue(bus.post(event));
        assertTrue(event.isCanceled());
        assertEquals(List.of("first"), calls);
    }

    @Test
    void rejectsCancellingNonCancelableEvent() {
        var event = new SampleEvent("x");
        assertFalse(event.isCanceled());
        assertThrows(UnsupportedOperationException.class, () -> event.setCanceled(true));
    }

    @Test
    void isolatesThrowingListener() {
        var bus = new EventBus("test");
        var received = new ArrayList<String>();
        bus.register(new Object() {
            @SubscribeEvent
            public void exploding(SampleEvent event) {
                throw new IllegalStateException("boom");
            }
        });
        bus.register(new Object() {
            @SubscribeEvent
            public void healthy(SampleEvent event) {
                received.add(event.payload());
            }
        });

        bus.post(new SampleEvent("still-delivered"));

        assertEquals(List.of("still-delivered"), received);
    }

    @Test
    void unregisterRemovesListener() {
        var bus = new EventBus("test");
        var recorder = new Recorder();
        bus.register(recorder);
        bus.unregister(recorder);

        bus.post(new SampleEvent("dropped"));

        assertTrue(recorder.received().isEmpty());
    }
}
