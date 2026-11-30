package br.com.payroll.portability.shared.observability;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Adds project and contract versions under {@code components.application} on {@code GET
 * /actuator/health}. Probe URLs and HTTP codes are unchanged.
 */
@Component("application")
public class ApplicationHealthIndicator implements HealthIndicator {

    private final ApplicationVersion version;

    public ApplicationHealthIndicator(ApplicationVersion version) {
        this.version = version;
    }

    @Override
    public Health health() {
        return Health.up()
                .withDetail("version", version.projectVersion())
                .withDetail("apiVersion", version.apiVersion())
                .build();
    }
}
