package com.interviewprep.contract;

public enum Language {
    JAVA("Java 21"),
    PYTHON("Python 3.12");

    private final String label;

    Language(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
