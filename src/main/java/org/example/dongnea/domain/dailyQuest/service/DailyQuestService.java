package org.example.dongnea.domain.dailyQuest.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse.Quest;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse.VisitedStore;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.dailyQuest.repository.DailyQuestRepository;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.enums.QuestStatus;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.ticket.TicketTransaction;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyQuestService {

    public static final int ASSIGN_COUNT = 5;
    public static final int MAX_COMPLETE_COUNT = 3;
    private static final int REWARD_TICKETS = 1;

    private final DailyQuestRepository dailyQuestRepository;
    private final StoreRepository storeRepository;
    private final ReceiptRepository receiptRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    public DailyQuestStatusResponse getStatus(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
        return toStatus(user);
    }

    // 카카오맵에서 고른 매장으로 퀘스트 생성. 그 사이 이미 배정됐으면 기존 퀘스트를 그대로 반환
    @Transactional
    public DailyQuestStatusResponse create(Long userId, List<KakaoPlace> places) {
        User user = lockUser(userId);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalTime questTime = user.getDailyQuestTime();

        if (nextAssignAt(user, now).isEmpty()) {
            LocalDate questDate = now.toLocalDate();
            LocalDateTime expiresAt = QuestSchedule.expiresAt(questDate, questTime);

            for (KakaoPlace place : places) {
                Store store = storeRepository.findByExternalPlaceId(place.id())
                        .orElseGet(() -> storeRepository.save(Store.create(
                                place.id(), place.name(), place.category(), place.address(),
                                place.latitude(), place.longitude(), null, null)));
                dailyQuestRepository.save(DailyQuest.create(user, store, store.getName(),
                        store.getName() + "에 방문하고 영수증을 인증해보세요.",
                        questDate, REWARD_TICKETS, expiresAt));
            }
        }
        return toStatus(user);
    }

    @Transactional
    public DailyQuestStatusResponse updateQuestTime(Long userId, LocalTime questTime) {
        User user = lockUser(userId);
        user.updateDailyQuestTime(questTime);
        return toStatus(user);
    }

    /**
     * 인증된 영수증의 매장이 진행 중인 퀘스트에 있으면 완료 처리하고 티켓을 지급한다.
     * 하루 최대 완료 수를 채웠으면 아무것도 하지 않는다.
     * 동시 요청으로 티켓이 더 지급되지 않도록, 호출하는 쪽에서 User를 잠근 상태여야 한다.
     */
    @Transactional
    public Optional<DailyQuest> completeByReceipt(User user, Receipt receipt) {
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<DailyQuest> found = dailyQuestRepository.findFirstByUserIdAndStoreIdAndStatusAndExpiresAtAfter(
                user.getId(), receipt.getStore().getId(), QuestStatus.OFFERED, now);

        if (found.isEmpty() || dailyQuestRepository.countByUserIdAndQuestDateAndStatus(
                user.getId(), found.get().getQuestDate(), QuestStatus.COMPLETED) >= MAX_COMPLETE_COUNT) {
            return Optional.empty();
        }

        DailyQuest quest = found.get();
        quest.complete(receipt, now);
        user.addTickets(quest.getRewardTickets());
        entityManager.persist(new TicketTransaction(quest));
        return found;
    }

    private User lockUser(Long userId) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
    }

    // 다음에 받을 수 있는 일시. 지금 받을 수 있으면 비어 있음
    private Optional<LocalDateTime> nextAssignAt(User user, LocalDateTime now) {
        return dailyQuestRepository.findFirstByUserIdOrderByQuestDateDesc(user.getId())
                .map(latest -> QuestSchedule.nextAssignAt(latest, user.getDailyQuestTime()))
                .filter(now::isBefore);
    }

    private DailyQuestStatusResponse toStatus(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<LocalDateTime> nextAssignAt = nextAssignAt(user, now);

        List<DailyQuest> quests = dailyQuestRepository.findFirstByUserIdOrderByQuestDateDesc(user.getId())
                .filter(latest -> latest.getExpiresAt().isAfter(now))
                .map(latest -> dailyQuestRepository.findAllWithStore(user.getId(), latest.getQuestDate()))
                .orElse(List.of());
        List<DailyQuest> completed = quests.stream()
                .filter(quest -> quest.getStatus() == QuestStatus.COMPLETED)
                .toList();
        boolean limitReached = completed.size() >= MAX_COMPLETE_COUNT;

        LocalDate today = now.toLocalDate();
        List<VisitedStore> visitedStores = receiptRepository
                .findVisitedStores(user.getId(), today.atStartOfDay(), today.plusDays(1).atStartOfDay()).stream()
                .map(VisitedStore::from)
                .toList();

        return new DailyQuestStatusResponse(
                nextAssignAt.isEmpty(),
                completed.size(),
                MAX_COMPLETE_COUNT,
                completed.stream().mapToInt(DailyQuest::getRewardTickets).sum(),
                dailyQuestRepository.countByUserIdAndStatus(user.getId(), QuestStatus.COMPLETED),
                user.getTicketBalance(),
                user.getDailyQuestTime(),
                nextAssignAt.orElse(null),
                quests.stream().map(quest -> Quest.of(quest, limitReached)).toList(),
                visitedStores);
    }
}
