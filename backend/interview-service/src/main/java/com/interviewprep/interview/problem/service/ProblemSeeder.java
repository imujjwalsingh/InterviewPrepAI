package com.interviewprep.interview.problem.service;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.domain.Problem;
import com.interviewprep.interview.problem.domain.ProblemStatus;
import com.interviewprep.interview.problem.domain.TestCase;
import com.interviewprep.interview.problem.repository.ProblemRepository;
import com.interviewprep.interview.problem.repository.TestCaseRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Seeds the problem bank from {@code classpath:problems/<slug>/} (format: docs/LLD.md section 10). Inserts slugs that
 * don't exist yet and never touches existing rows, so admin edits survive restarts.
 */
@Component
@Order(10)
public class ProblemSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProblemSeeder.class);

    private final ProblemRepository problems;
    private final TestCaseRepository testCases;
    private final ProblemAdminService adminService;
    private final TransactionTemplate transactions;
    private final JsonMapper jsonMapper;
    private final boolean enabled;
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    public ProblemSeeder(ProblemRepository problems, TestCaseRepository testCases, ProblemAdminService adminService,
            TransactionTemplate transactions, JsonMapper jsonMapper,
            @Value("${interviewprep.problems.seed:true}") boolean enabled) {
        this.problems = problems;
        this.testCases = testCases;
        this.adminService = adminService;
        this.transactions = transactions;
        this.jsonMapper = jsonMapper;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!enabled) {
            return;
        }
        Resource[] manifests = resolver.getResources("classpath*:problems/*/problem.json");
        int created = 0;
        for (Resource manifest : manifests) {
            try {
                if (seed(manifest)) {
                    created++;
                }
            } catch (RuntimeException | IOException e) {
                log.error("Could not seed problem from {}: {}", manifest, e.getMessage());
            }
        }
        log.info("Problem bank: {} manifests found, {} new problems seeded", manifests.length, created);
    }

    private boolean seed(Resource manifest) throws IOException {
        SeedManifest m;
        try (InputStream in = manifest.getInputStream()) {
            m = jsonMapper.readValue(in, SeedManifest.class);
        }
        if (problems.existsBySlug(m.slug())) {
            return false;
        }
        String statement = read(manifest.createRelative("statement.md"));
        String reference = read(manifest.createRelative("reference/Main.java"));
        Map<Language, String> starter = new EnumMap<>(Language.class);
        readOptional(manifest.createRelative("starter/Main.java")).ifPresent(code -> starter.put(Language.JAVA, code));
        readOptional(manifest.createRelative("starter/main.py")).ifPresent(code -> starter.put(Language.PYTHON, code));

        Resource[] inputs = resolver.getResources("classpath*:problems/" + m.slug() + "/tests/*.in");
        Arrays.sort(inputs, Comparator.comparing(Resource::getFilename));

        Problem.Definition definition = new Problem.Definition(m.slug(), m.title(), statement, m.constraints(),
                m.difficulty(), m.tags(), m.timeLimitMs(), m.memoryLimitMb(),
                m.comparator() == null ? ComparatorType.EXACT : m.comparator(), reference, m.referenceApproach(),
                m.expectedTimeComplexity(), m.expectedSpaceComplexity(), m.hints(),
                m.followUps() == null ? List.of() : m.followUps(), ProblemStatus.PUBLISHED);

        transactions.executeWithoutResult(tx -> {
            Problem problem = adminService.create(definition, starter);
            int order = 1;
            for (Resource input : inputs) {
                String outName = input.getFilename().replaceAll("\\.in$", ".out");
                try {
                    testCases.save(new TestCase(problem.getId(), read(input), read(input.createRelative(outName)),
                            order <= m.sampleCount(), order));
                } catch (IOException e) {
                    throw new IllegalStateException("Missing " + outName + " for " + m.slug(), e);
                }
                order++;
            }
        });
        return true;
    }

    private static String read(Resource resource) throws IOException {
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    private static java.util.Optional<String> readOptional(Resource resource) {
        try {
            return resource.exists() ? java.util.Optional.of(read(resource)) : java.util.Optional.empty();
        } catch (IOException e) {
            return java.util.Optional.empty();
        }
    }

    /** Shape of problem.json. Unknown fields are ignored. */
    record SeedManifest(String slug, String title, Difficulty difficulty, List<String> tags, int timeLimitMs,
            int memoryLimitMb, ComparatorType comparator, int sampleCount, String constraints, String referenceApproach,
            String expectedTimeComplexity, String expectedSpaceComplexity, List<String> hints, List<String> followUps) {
    }
}
