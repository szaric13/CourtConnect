package com.courtconnect.match;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** Both tests fail if MatchService stops locking the match row. */
class MatchConcurrencyTest extends IntegrationTest {

    @Test
    void noBasketIsLost() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String match = createMatch(ana, 2);
        post(match + "/join", luka);
        post(match + "/team/A", ana);
        post(match + "/team/B", luka);
        post(match + "/ready", ana);
        post(match + "/ready", luka);

        List<Integer> statuses = runTogether(Collections.nCopies(100,
                () -> post(match + "/score", ana, Map.of("team", "A", "points", 1)).andReturn().getResponse().getStatus()));

        assertThat(statuses).containsOnly(200);
        assertThat(json(get(match, ana)).get("scoreTeamA").asInt()).isEqualTo(100);
    }

    @Test
    void matchIsNeverOverbooked() throws Exception {
        String match = createMatch(register("creator"), 3);
        List<Callable<Integer>> joins = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String token = register("player" + i);
            joins.add(() -> post(match + "/join", token).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runTogether(joins);

        assertThat(statuses).filteredOn(status -> status == 200).hasSize(2);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(18);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM match_participants", Integer.class)).isEqualTo(3);
    }

    private static List<Integer> runTogether(List<Callable<Integer>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            List<Future<Integer>> futures = tasks.stream().map(task -> executor.submit(() -> {
                start.await();
                return task.call();
            })).toList();
            start.countDown();

            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
