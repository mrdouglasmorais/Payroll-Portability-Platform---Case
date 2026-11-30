package br.com.payroll.portability.shared.observability;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/**
 * Runtime project/build version (Maven) and HTTP contract major ({@code /api/v1}).
 *
 * <p>{@code version} = artifact in execution; {@code apiVersion} = path/contract major — never mix
 * the two.
 */
@Component
public class ApplicationVersion {

    public static final String API_VERSION = "v1";

    private final String projectVersion;

    public ApplicationVersion(@Autowired(required = false) BuildProperties buildProperties) {
        String version = buildProperties == null ? null : buildProperties.getVersion();
        this.projectVersion = version == null || version.isBlank() ? "unknown" : version;
    }

    /** Contract / URL major ({@code v1} for {@code /api/v1/...}). */
    public String apiVersion() {
        return API_VERSION;
    }

    /** Maven project version currently running (from {@code build-info}). */
    public String projectVersion() {
        return projectVersion;
    }
}
