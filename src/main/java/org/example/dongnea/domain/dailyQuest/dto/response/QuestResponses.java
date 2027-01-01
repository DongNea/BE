package org.example.dongnea.domain.dailyQuest.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse.Quest;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse.VisitedStore;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.store.entity.Store;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class QuestResponses {
    private QuestResponses() {}

    static String iconUrl(Store store) {
        String url = store.getIconUrl();
        return url == null || url.isBlank() ? "/images/quest-undiscovered.png" : url;
    }

    public record Daily(
            boolean assignable,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextAssignAt,
            @Schema(description = "현재 배정일. 유효한 배정이 없으면 null") LocalDate questDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expiresAt,
            int totalCount, int maxCompletableCount, int completedCount, List<Quest> quests) {}

    public record QuestDetail(
            Quest quest, LocalDate questDate, boolean canComplete,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expiresAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            String storeName, Map<String, Object> openingHours, List<String> imageUrls) {}

    public record Progress(
            LocalDate questDate, int totalCount, int maxCompletableCount, int completedCount,
            int remainingCompletionCount,
            @Schema(description = "완료 수 / 실제 달성 가능한 수 × 100", example = "66.67") double progressRate,
            int earnedTickets, int maxEarnableTickets, boolean limitReached,
            @Schema(description = "이번 회차에 퀘스트를 완료한 매장, 완료순") List<VisitedStore> todayVisitedStores) {}

    public record QuestSummary(long totalCompletedCount, int ticketBalance, long totalEarnedTickets) {}

    public record Completed(
            Long questId,
            @Schema(description = "달성한 매장 이름") String title,
            @Schema(description = "획득한 아이템 이름. 지급 기록이 없으면 null") String description,
            LocalDate questDate, int rewardTickets,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            Long storeId, String storeName, String iconUrl,
            @Schema(description = "기록 좌측 이미지. 지급 이미지가 없으면 매장 아이콘") String itemImageUrl,
            @Schema(description = "실제 지급 수량. 지급 내역이 없는 과거 기록은 0") int rewardItemCount,
            Long itemId, String itemName) {
        public static Completed from(DailyQuest q, Item item) {
            var store = q.getStore();
            String icon = QuestResponses.iconUrl(store);
            String image = item == null || item.getImageUrl() == null || item.getImageUrl().isBlank()
                    ? icon : item.getImageUrl();
            String itemName = item == null ? null : item.getName();
            return new Completed(q.getId(), store.getName(), itemName, q.getQuestDate(), q.getRewardTickets(),
                    q.getCompletedAt(), store.getId(), store.getName(), icon, image,
                    item == null ? 0 : 1, item == null ? null : item.getId(), itemName);
        }
    }
}
