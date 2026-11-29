package br.com.payroll.central.shared.observability;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/** Runtime Maven project version for Central (HTTP paths are unversioned). */
@Component
public class ApplicationVersion {

    private final String projectVersion;

    public ApplicationVersion(@Autowired(required = false) BuildProperties buildProperties) {
        String version = buildProperties == null ? null : buildProperties.getVersion();
        this.projectVersion = version == null || version.isBlank() ? "unknown" : version;
    }

    public String projectVersion() {
        return projectVersion;
    }
}
