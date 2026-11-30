package br.com.payroll.central.shared.observability;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** Surfaces Maven project version on {@code GET /actuator/health}. */
@Component("application")
public class ApplicationHealthIndicator implements HealthIndicator {

    private final ApplicationVersion version;

    public ApplicationHealthIndicator(ApplicationVersion version) {
        this.version = version;
    }

    @Override
    public Health health() {
        return Health.up().withDetail("version", version.projectVersion()).build();
    }
}
