package com.interviewprep.interview.session.domain;

import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** The candidate's code at a point in time (Run, Submit, or an idle pause). Powers replay and the AI's view of progress. */
@Getter
@Entity
@Table(name = "code_snapshots")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CodeSnapshot extends BaseEntity {

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "text")
    private String code;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 10)
    private SnapshotTrigger trigger;

    public CodeSnapshot(UUID sessionId, String code, String codeHash, SnapshotTrigger trigger) {
        this.sessionId = sessionId;
        this.code = code;
        this.codeHash = codeHash;
        this.trigger = trigger;
    }
}
