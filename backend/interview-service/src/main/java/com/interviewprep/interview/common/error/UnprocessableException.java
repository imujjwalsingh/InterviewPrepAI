package com.interviewprep.interview.common.error;

import org.springframework.http.HttpStatus;

/** The request is well-formed but can't be satisfied in the current state (e.g. no problem matches the filters). */
public class UnprocessableException extends ApiException {

    public UnprocessableException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, code, message);
    }
}
