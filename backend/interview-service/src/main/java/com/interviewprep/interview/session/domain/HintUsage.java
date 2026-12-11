package com.interviewprep.interview.session.domain;

import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A hint the candidate asked for. unique(session_id, level): each level can be given once. */
@Getter
@Entity
@Table(name = "hint_usages")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HintUsage extends BaseEntity {

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    public HintUsage(UUID sessionId, int level, String content) {
        this.sessionId = sessionId;
        this.level = level;
        this.content = content;
    }
}
