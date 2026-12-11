package com.interviewprep.worker.sandbox;

import com.interviewprep.worker.execution.ExecutionSlots;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** /actuator/health shows DOWN when the Docker daemon is unreachable, so orchestration can route around this worker. */
@Component("sandbox")
public class SandboxHealthIndicator implements HealthIndicator {

    private final DockerCliRuntime runtime;
    private final ExecutionSlots slots;

    public SandboxHealthIndicator(DockerCliRuntime runtime, ExecutionSlots slots) {
        this.runtime = runtime;
        this.slots = slots;
    }

    @Override
    public Health health() {
        Health.Builder builder = runtime.daemonAvailable() ? Health.up() : Health.down();
        return builder.withDetail("freeSlots", slots.available()).build();
    }
}
