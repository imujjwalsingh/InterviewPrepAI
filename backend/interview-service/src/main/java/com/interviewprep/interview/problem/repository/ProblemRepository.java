package com.interviewprep.interview.problem.repository;

import com.interviewprep.interview.problem.domain.Problem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProblemRepository extends JpaRepository<Problem, UUID> {

    Optional<Problem> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<Problem> findAllByOrderByDifficultyAscTitleAsc();

    @Query(value = "select id from problems where status = 'PUBLISHED' and difficulty = :difficulty",
            nativeQuery = true)
    List<UUID> findPublishedIds(@Param("difficulty") String difficulty);

    /** {@code tags @> ["topic"]} uses the GIN index on the jsonb column. */
    @Query(value = """
            select id from problems
            where status = 'PUBLISHED' and difficulty = :difficulty
              and tags @> jsonb_build_array(cast(:topic as text))
            """, nativeQuery = true)
    List<UUID> findPublishedIdsByTopic(@Param("difficulty") String difficulty, @Param("topic") String topic);

    @Query(value = """
            select t.tag as topic, count(*) as count
            from problems p cross join lateral jsonb_array_elements_text(p.tags) as t(tag)
            where p.status = 'PUBLISHED'
            group by t.tag
            order by t.tag
            """, nativeQuery = true)
    List<TopicCount> countPublishedByTopic();

    interface TopicCount {
        String getTopic();

        long getCount();
    }
}
