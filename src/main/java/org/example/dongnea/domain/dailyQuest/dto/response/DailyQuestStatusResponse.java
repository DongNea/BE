package org.example.dongnea.domain.dailyQuest.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.receipt.enums.QuestStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record DailyQuestStatusResponse(
        @Schema(description = "true면 위치를 보내 새 퀘스트를 받을 수 있음")
        boolean assignable,
        @Schema(description = "이번 일일 퀘스트에서 완료한 수")
        int completedCount,
        @Schema(description = "하루에 완료할 수 있는 최대 수", example = "3")
        int maxCompletableCount,
        @Schema(description = "이번 일일 퀘스트로 받은 티켓 수")
        int earnedTickets,
        @Schema(description = "지금까지 완료한 전체 퀘스트 수")
        long totalCompletedCount,
        @Schema(description = "보유 티켓 수")
        int ticketBalance,
        @JsonFormat(pattern = "HH:mm")
        @Schema(type = "string", description = "매일 퀘스트를 받는 시간", example = "09:00")
        LocalTime dailyQuestTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @Schema(description = "다음 퀘스트를 받을 수 있는 일시. 지금 받을 수 있으면 null")
        LocalDateTime nextAssignAt,
        @Schema(description = "진행 중인 퀘스트. 아직 받지 않았거나 만료됐으면 빈 배열")
        List<Quest> quests,
        @Schema(description = "이번 일일 퀘스트를 완료한 매장. 먼저 완료한 순")
        List<VisitedStore> todayVisitedStores
) {
    public enum State {
        AVAILABLE,
        COMPLETED,
        LOCKED      // 하루 최대 완료 수를 채워 더 진행할 수 없음
    }

    public record Quest(
            Long questId,
            @Schema(description = "AVAILABLE 진행 가능, COMPLETED 완료, LOCKED 하루 최대 수를 채워 진행 불가")
            State state,
            String title,
            String description,
            int rewardTickets,
            Long storeId,
            @Schema(description = "대형마트처럼 해당하는 카테고리가 없으면 null")
            StoreCategory category,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            @Schema(description = "아직 아이콘이 없는 매장이면 null")
            String iconUrl
    ) {
        public static Quest of(DailyQuest quest, boolean limitReached) {
            Store store = quest.getStore();
            State state = quest.getStatus() == QuestStatus.COMPLETED ? State.COMPLETED
                    : limitReached ? State.LOCKED : State.AVAILABLE;
            return new Quest(quest.getId(), state, quest.getTitle(), quest.getDescription(),
                    quest.getRewardTickets(), store.getId(), store.getCategory(), store.getAddress(),
                    store.getLatitude(), store.getLongitude(), store.getIconUrl());
        }
    }

    public record VisitedStore(Long storeId, String name, String iconUrl) {
        public static VisitedStore from(Store store) {
            return new VisitedStore(store.getId(), store.getName(), store.getIconUrl());
        }
    }
}
