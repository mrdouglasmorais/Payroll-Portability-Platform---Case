package br.com.payroll.central.adapter.web;

import br.com.payroll.central.shared.observability.ApplicationVersion;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RootController {

    private final ApplicationVersion version;

    public RootController(ApplicationVersion version) {
        this.version = version;
    }

    @GetMapping("/status")
    public Map<String, String> status() {
        return Map.of(
                "service", "central-simulator",
                "version", version.projectVersion(),
                "milestone", "M1",
                "status", "UP");
    }
}
