package com.interviewprep.interview.submission.service;

import com.interviewprep.contract.ExecutionPurpose;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.interview.problem.service.ProblemModels.ExecutionSpec;
import com.interviewprep.interview.submission.domain.Submission;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;

/** Turns a submission + the problem's tests into the Kafka message for the workers. */
@Component
public class ExecutionRequestFactory {

    private final Clock clock;

    public ExecutionRequestFactory(Clock clock) {
        this.clock = clock;
    }

    public ExecutionRequest build(Submission submission, ExecutionSpec spec) {
        List<TestCasePayload> tests = spec.tests().stream()
                .map(t -> new TestCasePayload(t.id(), t.orderNo(), t.input(), t.expectedOutput(), !t.sample()))
                .toList();
        ExecutionPurpose purpose = switch (submission.getType()) {
            case RUN -> ExecutionPurpose.RUN;
            case SUBMIT -> ExecutionPurpose.SUBMIT;
            case VALIDATION -> ExecutionPurpose.VALIDATION;
        };
        return new ExecutionRequest(submission.getId(), purpose, submission.getSessionId(), submission.getProblemId(),
                submission.getLanguage(), submission.getCode(), spec.timeLimitMs(), spec.memoryLimitMb(),
                spec.comparator(), tests, clock.instant());
    }
}
