package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TourTest {

    @Test
    void theTourHasAHeaderAndOneLineForEachStop() {
        String[] lines = Tour.render().split("\n");
        assertThat(lines).hasSize(Tour.STOPS.size() + 1);
        assertThat(lines[0]).startsWith("ch   command");
    }

    @Test
    void chaptersGoUpAndNeedsAreFromTheFixedList() {
        int last = 0;
        for (Tour.Stop s : Tour.STOPS) {
            assertThat(s.chapter()).isGreaterThan(last);
            last = s.chapter();
            assertThat(java.util.List.of("nothing", "database", "model", "both").contains(s.needs())).isTrue();
        }
    }

    @Test
    void theLastStopIsTheLaunchCheck() {
        assertThat(Tour.STOPS.get(Tour.STOPS.size() - 1).command()).isEqualTo("launch-check");
    }
}
