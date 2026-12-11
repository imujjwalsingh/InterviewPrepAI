package com.interviewprep.interview.interviewer.llm;

/**
 * Structured answer of the "is the candidate heading the right way?" check.
 *
 * @param concern one sentence for the interviewer when {@code onTrack} is false (never shown verbatim to the candidate)
 */
public record DirectionAssessment(boolean onTrack, String concern) {
}
