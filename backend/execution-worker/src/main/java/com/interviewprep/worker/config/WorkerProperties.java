package com.interviewprep.worker.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Worker tuning. Defaults live in application.yml so every knob is visible in one place.
 *
 * @param maxParallelExecutions containers this host runs at once (Semaphore), independent of consumer threads
 */
@Validated
@ConfigurationProperties("worker")
public record WorkerProperties(
        @NotBlank String id,
        @Min(1) int maxParallelExecutions,
        @NotBlank String dockerBinary,
        @Valid @NotNull Images images,
        @Valid @NotNull Sandbox sandbox,
        @Valid @NotNull Limits limits) {

    public record Images(@NotBlank String java, @NotBlank String python) {
    }

    /** Resource limits applied to every container (`docker run` flags). */
    public record Sandbox(
            @Min(16) int pidsLimit,
            double cpus,
            @Min(8) int workdirTmpfsMb,
            @Min(4) int tmpTmpfsMb,
            @Min(128) int minContainerMemoryMb,
            @Min(1) long maxFileSizeBytes,
            @NotNull Duration maxContainerTtl) {
    }

    /** Per-step deadlines and output caps. */
    public record Limits(
            @NotNull Duration startTimeout,
            @NotNull Duration uploadTimeout,
            @NotNull Duration compileTimeout,
            @NotNull Duration execGrace,
            @Min(1024) int stdoutMinCaptureBytes,
            @Min(1024) int stdoutMaxCaptureBytes,
            @Min(1024) int stderrCaptureBytes,
            @Min(256) int displayOutputBytes,
            @Min(1) int stopAfterTimeouts) {
    }
}
