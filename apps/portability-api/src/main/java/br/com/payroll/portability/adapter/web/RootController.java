package br.com.payroll.portability.adapter.web;

import br.com.payroll.portability.shared.observability.ApplicationVersion;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RootController {

    private final ApplicationVersion version;

    public RootController(ApplicationVersion version) {
        this.version = version;
    }

    @GetMapping("/api/v1/status")
    public Map<String, String> status() {
        return Map.of(
                "service", "portability-api",
                "apiVersion", version.apiVersion(),
                "version", version.projectVersion(),
                "milestone", "M10",
                "status", "UP");
    }
}
