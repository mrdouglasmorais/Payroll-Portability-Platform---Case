package br.com.payroll.portability.shared.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.info.BuildProperties;

class ApplicationHealthIndicatorTest {

    @Test
    void healthExposesProjectAndApiVersions() {
        Properties properties = new Properties();
        properties.setProperty("version", "0.1.0-SNAPSHOT");
        ApplicationVersion version = new ApplicationVersion(new BuildProperties(properties));

        Health health = new ApplicationHealthIndicator(version).health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals("0.1.0-SNAPSHOT", health.getDetails().get("version"));
        assertEquals("v1", health.getDetails().get("apiVersion"));
    }

    @Test
    void missingBuildInfoIsUnknown() {
        ApplicationVersion version = new ApplicationVersion(null);
        assertEquals("unknown", version.projectVersion());
        assertEquals("v1", version.apiVersion());
    }
}
