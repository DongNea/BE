package org.example.dongnea.domain.receipt.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.item.signature.SignatureService.Reward;

import java.time.LocalDateTime;

public record ReceiptVerifyResponse(
        Long receiptId,
        int amount,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime purchasedAt,
        StoreInfo store,
        Reward signatureReward,
        CompletedQuest completedQuest   // 이 영수증으로 완료한 일일 퀘스트가 없으면 null
) {
    public record CompletedQuest(
            Long questId,
            String title,
            int rewardTickets,
            int ticketBalance   // 지급 후 보유 티켓 수
    ) {
        private static CompletedQuest from(DailyQuest quest) {
            return new CompletedQuest(quest.getId(), quest.getTitle(), quest.getRewardTickets(),
                    quest.getUser().getTicketBalance());
        }
    }

    public record StoreInfo(
            Long storeId,
            String name,
            StoreCategory category,     // 해당하는 카테고리가 없는 매장이면 null
            String address,
            String iconUrl,     // 아직 아이콘이 없는 매장이면 null
            boolean isNewStore
    ) {
    }

    public static ReceiptVerifyResponse of(Receipt receipt, Store store, boolean isNewStore,
                                           DailyQuest completedQuest, Reward reward) {
        return new ReceiptVerifyResponse(
                receipt.getId(),
                receipt.getAmount(),
                receipt.getPurchasedAt(),
                new StoreInfo(store.getId(), store.getName(), store.getCategory(),
                        store.getAddress(), store.getIconUrl(), isNewStore),
                reward, completedQuest == null ? null : CompletedQuest.from(completedQuest)
        );
    }
}
