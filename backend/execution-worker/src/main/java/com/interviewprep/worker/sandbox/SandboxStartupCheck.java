package com.interviewprep.worker.sandbox;

import com.interviewprep.worker.config.WorkerProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Logs loudly at startup if the Docker daemon or a sandbox image is missing (the worker still starts). */
@Component
public class SandboxStartupCheck {

    private static final Logger log = LoggerFactory.getLogger(SandboxStartupCheck.class);

    private final DockerCliRuntime runtime;
    private final WorkerProperties properties;

    public SandboxStartupCheck(DockerCliRuntime runtime, WorkerProperties properties) {
        this.runtime = runtime;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void check() {
        if (!runtime.daemonAvailable()) {
            log.error("Docker daemon is not reachable via '{}'. Every execution will fail with INTERNAL_ERROR "
                    + "until it is.", properties.dockerBinary());
            return;
        }
        for (String image : new String[] {properties.images().java(), properties.images().python()}) {
            if (runtime.imageExists(image)) {
                log.info("Sandbox image ready: {}", image);
            } else {
                log.error("Sandbox image '{}' not found. Build it with scripts/build-sandbox-images.sh", image);
            }
        }
    }
}
