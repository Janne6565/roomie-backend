package com.janne6565.roomie.services.metrics;

import com.janne6565.roomie.repository.ApartmentRepository;
import com.janne6565.roomie.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Roomie's own meters. Counts are read from the database on a timer, not per export, so the
 * cost of a gauge does not grow with how often it is polled. Labels are fixed small sets: the
 * whole cluster shares one series budget.
 */
@Slf4j
@Component
public class RoomieMetrics {

    private static final Duration WEEK = Duration.ofDays(7);
    private static final Duration DAY = Duration.ofDays(1);

    private final MeterRegistry registry;
    private final UserRepository userRepository;
    private final ApartmentRepository apartmentRepository;

    private final AtomicLong users = new AtomicLong();
    private final AtomicLong usersNew7d = new AtomicLong();
    private final AtomicLong usersActive1d = new AtomicLong();
    private final AtomicLong apartments = new AtomicLong();

    public RoomieMetrics(MeterRegistry registry, UserRepository userRepository, ApartmentRepository apartmentRepository) {
        this.registry = registry;
        this.userRepository = userRepository;
        this.apartmentRepository = apartmentRepository;
        Gauge.builder("roomie.users.total", users, AtomicLong::get).description("Accounts").register(registry);
        Gauge.builder("roomie.users.new.7d", usersNew7d, AtomicLong::get).description("Sign-ups in the last 7 days").register(registry);
        Gauge.builder("roomie.users.active.1d", usersActive1d, AtomicLong::get).description("Accounts seen in the last day").register(registry);
        Gauge.builder("roomie.apartments.synced", apartments, AtomicLong::get).description("Synced, not deleted apartments").register(registry);
        // Registered at zero so a dashboard shows 0, not "no data", before the first event.
        for (String method : new String[] {"password", "password-register", "google", "github"}) {
            for (String outcome : new String[] {"success", "failure"}) {
                counter("roomie.auth.signins", "method", method, "outcome", outcome);
            }
        }
        for (String outcome : new String[] {"created", "updated", "conflict", "deleted"}) {
            counter("roomie.sync.writes", "outcome", outcome);
        }
        for (String kind : new String[] {"search", "model-info", "model-file"}) {
            for (String outcome : new String[] {"hit", "miss", "error"}) {
                counter("roomie.ikea.requests", "kind", kind, "outcome", outcome);
            }
        }
        for (String outcome : new String[] {"hit", "miss", "error"}) {
            counter("roomie.polypizza.requests", "kind", "search", "outcome", outcome);
        }
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 300_000)
    public void refreshGauges() {
        try {
            Instant now = Instant.now();
            users.set(userRepository.count());
            usersNew7d.set(userRepository.countByCreatedAtAfter(now.minus(WEEK)));
            usersActive1d.set(userRepository.countByLastSeenAtAfter(now.minus(DAY)));
            apartments.set(apartmentRepository.countByDeletedFalse());
        } catch (RuntimeException ex) {
            log.error("Could not refresh the Roomie gauges", ex);
        }
    }

    public void signIn(String method, boolean success) {
        counter("roomie.auth.signins", "method", method, "outcome", success ? "success" : "failure").increment();
    }

    public void syncWrite(String outcome) {
        counter("roomie.sync.writes", "outcome", outcome).increment();
    }

    /** {@code outcome}: hit (served from cache), miss (fetched from IKEA), error. */
    public void ikea(String kind, String outcome) {
        counter("roomie.ikea.requests", "kind", kind, "outcome", outcome).increment();
    }

    public void polyPizza(String kind, String outcome) {
        counter("roomie.polypizza.requests", "kind", kind, "outcome", outcome).increment();
    }

    /** Invite links made and revoked, people joining, leaving and being removed. */
    public void sharing(String event) {
        counter("roomie.sharing", "event", event).increment();
    }

    private Counter counter(String name, String... tags) {
        return Counter.builder(name).tags(tags).register(registry);
    }
}
