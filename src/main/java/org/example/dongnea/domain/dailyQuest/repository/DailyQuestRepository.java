package org.example.dongnea.domain.dailyQuest.repository;

import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.receipt.enums.QuestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DailyQuestRepository extends JpaRepository<DailyQuest, Long> {

    // 가장 최근에 배정된 퀘스트 중 하나
    Optional<DailyQuest> findFirstByUserIdOrderByQuestDateDesc(Long userId);

    @Query("select q from DailyQuest q join fetch q.store "
            + "where q.user.id = :userId and q.questDate = :questDate order by q.id")
    List<DailyQuest> findAllWithStore(@Param("userId") Long userId, @Param("questDate") LocalDate questDate);

    Optional<DailyQuest> findFirstByUserIdAndStoreIdAndStatusAndExpiresAtAfter(
            Long userId, Long storeId, QuestStatus status, LocalDateTime now);

    long countByUserIdAndStatus(Long userId, QuestStatus status);

    @EntityGraph(attributePaths = "store")
    Page<DailyQuest> findByUserIdAndStatusOrderByCompletedAtDescIdDesc(
            Long userId, QuestStatus status, Pageable pageable);

    interface Totals {
        long getCompletedCount();
        long getEarnedTickets();
    }

    @Query("select count(q) as completedCount, coalesce(sum(q.rewardTickets), 0) as earnedTickets "
            + "from DailyQuest q where q.user.id = :uid and q.status = :status")
    Totals totals(@Param("uid") Long uid, @Param("status") QuestStatus status);

    int countByUserIdAndQuestDateAndStatus(Long userId, LocalDate questDate, QuestStatus status);
}
