package org.example.dongnea.domain.dailyQuest.service;

import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

// 퀘스트는 하루에 한 번 받을 수 있고, 받은 날(questDate)의 다음 날 설정 시간에 만료됨
final class QuestSchedule {

    private QuestSchedule() {
    }

    static LocalDateTime expiresAt(LocalDate questDate, LocalTime questTime) {
        return questDate.plusDays(1).atTime(questTime);
    }

    // 설정 시간을 바꿔도 진행 중인 퀘스트가 끝나기 전이나 같은 날짜에는 다시 받을 수 없음
    static LocalDateTime nextAssignAt(DailyQuest latest, LocalTime questTime) {
        LocalDateTime nextQuestTime = expiresAt(latest.getQuestDate(), questTime);
        return latest.getExpiresAt().isAfter(nextQuestTime) ? latest.getExpiresAt() : nextQuestTime;
    }
}
