package com.interviewprep.interview.problem.web;

import com.interviewprep.interview.problem.domain.Problem;
import com.interviewprep.interview.problem.service.ProblemAdminService;
import com.interviewprep.interview.problem.web.dto.ProblemAdminDtos.ProblemAdminSummary;
import com.interviewprep.interview.problem.web.dto.ProblemAdminDtos.ProblemAdminView;
import com.interviewprep.interview.problem.web.dto.ProblemAdminDtos.ProblemUpsertRequest;
import com.interviewprep.interview.problem.web.dto.ProblemAdminDtos.TestCaseUpsertRequest;
import com.interviewprep.interview.problem.web.dto.ProblemAdminDtos.TestCaseView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Problem bank management. Secured by role in SecurityConfig (/api/admin/** requires ROLE_ADMIN). */
@Tag(name = "Admin: problems")
@RestController
@RequestMapping("/api/admin/problems")
public class ProblemAdminController {

    private final ProblemAdminService service;

    public ProblemAdminController(ProblemAdminService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProblemAdminSummary> list() {
        return service.list().stream().map(p -> {
            long[] counts = service.testCounts(p.getId());
            return new ProblemAdminSummary(p.getId(), p.getSlug(), p.getTitle(), p.getDifficulty(), p.getTags(),
                    p.getStatus(), p.getValidationStatus(), counts[0], counts[1]);
        }).toList();
    }

    @GetMapping("/{id}")
    public ProblemAdminView get(@PathVariable UUID id) {
        return view(service.get(id));
    }

    @Operation(summary = "Create a problem (add test cases separately, then validate)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProblemAdminView create(@Valid @RequestBody ProblemUpsertRequest request) {
        return view(service.create(request.toDefinition(), request.starterCode()));
    }

    @PutMapping("/{id}")
    public ProblemAdminView update(@PathVariable UUID id, @Valid @RequestBody ProblemUpsertRequest request) {
        return view(service.update(id, request.toDefinition(), request.starterCode()));
    }

    @Operation(summary = "Archive (soft delete): past sessions keep referring to it")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID id) {
        service.archive(id);
    }

    @GetMapping("/{id}/testcases")
    public List<TestCaseView> testCases(@PathVariable UUID id) {
        return service.testCases(id).stream().map(TestCaseView::from).toList();
    }

    @PostMapping("/{id}/testcases")
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseView addTestCase(@PathVariable UUID id, @Valid @RequestBody TestCaseUpsertRequest request) {
        return TestCaseView.from(service.addTestCase(id, request.input(), request.expectedOutput(), request.sample(),
                request.orderNo()));
    }

    @PutMapping("/{id}/testcases/{testCaseId}")
    public TestCaseView updateTestCase(@PathVariable UUID id, @PathVariable UUID testCaseId,
            @Valid @RequestBody TestCaseUpsertRequest request) {
        return TestCaseView.from(service.updateTestCase(id, testCaseId, request.input(), request.expectedOutput(),
                request.sample(), request.orderNo()));
    }

    @DeleteMapping("/{id}/testcases/{testCaseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTestCase(@PathVariable UUID id, @PathVariable UUID testCaseId) {
        service.deleteTestCase(id, testCaseId);
    }

    private ProblemAdminView view(Problem problem) {
        return ProblemAdminView.from(problem, service.starterCode(problem.getId()), service.testCounts(problem.getId()));
    }
}
