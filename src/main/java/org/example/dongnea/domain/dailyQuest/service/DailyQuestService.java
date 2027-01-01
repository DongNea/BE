package org.example.dongnea.domain.dailyQuest.service;

import jakarta.persistence.EntityManager;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import java.util.HashMap;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.common.response.PageResponse;
import org.example.dongnea.domain.dailyQuest.dto.response.QuestResponses.*;
import org.example.dongnea.domain.dailyQuest.exception.DailyQuestErrorCode;
import org.springframework.data.domain.PageRequest;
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
import java.util.Comparator;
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
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    public DailyQuestStatusResponse getStatus(Long userId) {
        return toStatus(owner(userId));
    }

    // 카카오맵에서 고른 매장으로 퀘스트 생성. 그 사이 이미 배정됐으면 기존 퀘스트를 그대로 반환
    @Transactional
    public DailyQuestStatusResponse create(Long userId, List<KakaoPlace> places) {
        User user = lockUser(userId);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalTime questTime = user.getDailyQuestTime();

        if (nextAssignAt(dailyQuestRepository.findFirstByUserIdOrderByQuestDateDesc(userId), user, now).isEmpty()) {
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
    private Optional<LocalDateTime> nextAssignAt(Optional<DailyQuest> last, User user, LocalDateTime now) {
        return last
                .map(latest -> QuestSchedule.nextAssignAt(latest, user.getDailyQuestTime()))
                .filter(now::isBefore);
    }

    private record Current(List<DailyQuest> quests, List<DailyQuest> completed, LocalDateTime next) {
        LocalDate date() {
            return quests.isEmpty() ? null : quests.get(0).getQuestDate();
        }

        boolean locked() {
            return completed.size() >= MAX_COMPLETE_COUNT;
        }

        List<Quest> cards() {
            return quests.stream().map(q -> Quest.of(q, locked())).toList();
        }

        int earned() {
            return completed.stream().mapToInt(DailyQuest::getRewardTickets).sum();
        }

        List<VisitedStore> visited() {
            return completed.stream().map(q -> VisitedStore.from(q.getStore())).toList();
        }
    }

    private Current current(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        var latest = dailyQuestRepository.findFirstByUserIdOrderByQuestDateDesc(user.getId());
        var next = nextAssignAt(latest, user, now).orElse(null);
        List<DailyQuest> quests = latest.filter(q -> q.getExpiresAt().isAfter(now))
                .map(q -> dailyQuestRepository.findAllWithStore(user.getId(), q.getQuestDate()))
                .orElse(List.of());
        List<DailyQuest> completed = quests.stream()
                .filter(quest -> quest.getStatus() == QuestStatus.COMPLETED)
                .sorted(Comparator.comparing(DailyQuest::getCompletedAt))
                .toList();
        return new Current(quests, completed, next);
    }

    private User owner(Long uid) {
        return userRepository.findById(uid).orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
    }

    private DailyQuestStatusResponse toStatus(User user) {
        Current c = current(user);
        return new DailyQuestStatusResponse(
                c.next() == null, c.completed().size(), MAX_COMPLETE_COUNT, c.earned(),
                dailyQuestRepository.countByUserIdAndStatus(user.getId(), QuestStatus.COMPLETED),
                user.getTicketBalance(), user.getDailyQuestTime(), c.next(), c.cards(), c.visited());
    }

    public Daily daily(Long uid) {
        Current c = current(owner(uid));
        return new Daily(c.next() == null, c.next(), c.date(),
                c.quests().isEmpty() ? null : c.quests().get(0).getExpiresAt(),
                c.quests().size(), MAX_COMPLETE_COUNT, c.completed().size(), c.cards());
    }

    public QuestDetail detail(Long uid, long questId) {
        Current c = current(owner(uid));
        var q = c.quests().stream().filter(it -> it.getId() == questId).findFirst()
                .orElseThrow(() -> new CustomException(DailyQuestErrorCode.QUEST_NOT_FOUND));
        Store store = q.getStore();
        return new QuestDetail(Quest.of(q, c.locked()), q.getQuestDate(),
                !c.locked() && q.getStatus() == QuestStatus.OFFERED, q.getExpiresAt(), q.getCompletedAt(),
                store.getName(), store.getOpeningHours(), store.getImageUrls() == null ? List.of() : store.getImageUrls());
    }

    public Progress progress(Long uid) {
        Current c = current(owner(uid));
        int target = Math.min(MAX_COMPLETE_COUNT, c.quests().size());
        int done = c.completed().size();
        return new Progress(c.date(), c.quests().size(), MAX_COMPLETE_COUNT, done, target - done,
                target == 0 ? 0 : Math.round(done * 10000.0 / target) / 100.0,
                c.earned(), target * REWARD_TICKETS, c.locked(), c.visited());
    }

    public QuestSummary summary(Long uid) {
        User user = owner(uid);
        var totals = dailyQuestRepository.totals(uid, QuestStatus.COMPLETED);
        return new QuestSummary(totals.getCompletedCount(), user.getTicketBalance(), totals.getEarnedTickets());
    }

    public PageResponse<Completed> completed(Long uid, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.BAD_REQUEST);
        }
        var quests = dailyQuestRepository.findByUserIdAndStatusOrderByCompletedAtDescIdDesc(
                uid, QuestStatus.COMPLETED, PageRequest.of(page, size));
        var receiptIds = quests.stream().map(DailyQuest::getReceipt).filter(Objects::nonNull)
                .map(Receipt::getId).toList();
        var rewards = new HashMap<Long, Item>();
        if (!receiptIds.isEmpty()) {
            entityManager.createQuery("""
                    select u from UserItem u join fetch u.item i
                    where u.user.id = :uid and u.receipt.id in :ids and u.acquisitionType = :source
                    and i.itemType = :type order by u.id
                    """, UserItem.class)
                    .setParameter("uid", uid).setParameter("ids", receiptIds)
                    .setParameter("source", UserItem.AcquisitionType.RECEIPT)
                    .setParameter("type", Item.Type.SIGNATURE).getResultList()
                    .forEach(u -> rewards.putIfAbsent(u.getReceipt().getId(), u.getItem()));
        }
        return PageResponse.from(quests.map(q -> Completed.from(q,
                q.getReceipt() == null ? null : rewards.get(q.getReceipt().getId()))));
    }
}
