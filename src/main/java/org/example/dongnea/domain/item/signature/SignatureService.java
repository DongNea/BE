package org.example.dongnea.domain.item.signature;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.item.custom.CustomImageClient;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SignatureService {
    private final EntityManager em;
    private final CustomImageClient images;
    private final S3Uploader storage;
    private final Clock clock;

    private record Design(String label, Item.Category category, String prompt) {}
    private static final List<Design> DESIGNS = List.of(
            new Design("테이블", Item.Category.FURNITURE, "a signature low coffee table"),
            new Design("무드등", Item.Category.PROP, "a sculptural tabletop lamp"),
            new Design("러그", Item.Category.RUG, "a patterned rug aligned to the isometric floor"),
            new Design("벽장식", Item.Category.WALL_DECOR, "a framed wall ornament with no lettering"),
            new Design("소파", Item.Category.FURNITURE, "a cozy two-seat sofa"));
    private static final List<Integer> UNLOCK_AT = List.of(1, 3, 6, 9, 12);
    // 아직 만들어지지 않은 아이템에 보여줄 선물 상자
    private static final String UNDISCOVERED_IMAGE_URL = "https://dongnea.s3.ap-northeast-2.amazonaws.com"
            + "/items/default/%EC%84%A0%EB%AC%BC+%EC%83%81%EC%9E%90.png";

    public enum State { UNDISCOVERED, UNOWNED, OWNED }
    public record Slot(int slotNumber, int unlockAtVisit, State state,
                       Long itemId, String name, String imageUrl, long ownedCount) {}
    public record Collection(Long storeId, String storeName, long visitCount, boolean receivedToday,
                             int totalCount, long collectedCount, List<Slot> items) {}

    @Transactional(readOnly = true)
    public Collection list(Long uid, Long storeId) {
        Store store = em.find(Store.class, storeId);
        if (store == null) throw new CustomException(StoreErrorCode.STORE_NOT_FOUND);
        var items = catalog(store.getExternalPlaceId(), false);
        var history = visits(uid, store.getExternalPlaceId(), LocalDate.now(clock));
        Map<Long, Long> counts = new HashMap<>();
        em.createQuery("""
                select u.item.id, count(u) from UserItem u where u.user.id = :uid
                and u.item.store.id = :store group by u.item.id
                """, Object[].class).setParameter("uid", uid).setParameter("store", storeId)
                .getResultList().forEach(row -> counts.put((Long) row[0], (Long) row[1]));
        List<Slot> slots = new ArrayList<>();
        for (int n = 1; n <= DESIGNS.size(); n++) {
            Item item = items.get(n);
            int unlock = UNLOCK_AT.get(n - 1);
            if (item == null) {
                slots.add(new Slot(n, unlock, State.UNDISCOVERED, null, null, UNDISCOVERED_IMAGE_URL, 0));
            } else {
                long count = counts.getOrDefault(item.getId(), 0L);
                slots.add(new Slot(n, unlock, count > 0 ? State.OWNED : State.UNOWNED,
                        item.getId(), item.getName(), item.getImageUrl(), count));
            }
        }
        return new Collection(storeId, store.getName(), history.days(), history.alreadyGranted(),
                slots.size(), slots.stream().filter(s -> s.state() == State.OWNED).count(), slots);
    }

    static int slot(int visit) {
        // 1~2회 A, 3~5회 B, …, 12~14회 E. 15회부터 A~E를 각각 3회씩 반복한다.
        return 1 + (visit / 3) % DESIGNS.size();
    }

    public record Draft(int slot, String url) {}
    public record Reward(boolean granted, int visitCount, Integer slotNumber, boolean isNew,
                         Long itemId, Long userItemId, String name, String imageUrl) {}

    // Only paid-out receipt days count. Earlier quest rewards are included.
    private record Visits(long days, boolean alreadyGranted) {}

    private Visits visits(Long uid, String placeId, LocalDate date) {
        Object[] row = em.createQuery("""
                select count(distinct cast(r.purchasedAt as LocalDate)), max(r.purchasedAt)
                from UserItem u join u.receipt r
                where u.user.id = :uid and r.store.externalPlaceId = :place
                and u.acquisitionType = :source and u.item.itemType = :type
                and r.purchasedAt < :end
                """, Object[].class)
                .setParameter("uid", uid).setParameter("place", placeId)
                .setParameter("source", UserItem.AcquisitionType.RECEIPT)
                .setParameter("type", Item.Type.SIGNATURE)
                .setParameter("end", date.plusDays(1).atStartOfDay()).getSingleResult();
        return new Visits((Long) row[0], row[1] != null && ((LocalDateTime) row[1]).toLocalDate().equals(date));
    }

    // Existing unnumbered signatures are assigned in ID order before generating any new slots.
    Map<Integer, Item> catalog(String placeId, boolean lock) {
        var query = em.createQuery("""
                select i from Item i where i.store.externalPlaceId = :place and i.itemType = :type
                and i.status = :active order by i.id
                """, Item.class).setParameter("place", placeId).setParameter("type", Item.Type.SIGNATURE)
                .setParameter("active", Item.Status.ACTIVE);
        if (lock) query.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        var items = query.getResultList();
        Map<Integer, Item> result = new HashMap<>();
        for (Item item : items) {
            if (item.getSignatureSlot() != null) result.put(item.getSignatureSlot(), item);
        }
        for (Item item : items) {
            if (result.size() >= DESIGNS.size()) break;
            if (item.getSignatureSlot() != null) continue;
            int number = 1;
            while (result.containsKey(number)) number++;
            if (lock) item.assignSlot(number);
            result.put(number, item);
        }
        return result;
    }

    // Caller waits for the image, but no database transaction remains open during Gemini or S3 calls.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Draft prepare(Long uid, KakaoPlace place, LocalDate date, Instant deadline) {
        Visits history = visits(uid, place.id(), date);
        if (history.alreadyGranted()) return null;
        int number = slot(Math.toIntExact(history.days() + 1));
        if (catalog(place.id(), false).containsKey(number)) return null;
        // Gemini 연결 및 응답 대기 310초와 이미지 업로드 20초를 확보한다.
        if (clock.instant().plusSeconds(330).isAfter(deadline)) {
            throw new CustomException(ReceiptErrorCode.VERIFY_TIMEOUT);
        }
        try {
            String category = place.category() == null ? "local shop" : place.category().name();
            byte[] png = images.generateSignature(place.name(), category, DESIGNS.get(number - 1).prompt());
            String url = storage.uploadSignatureImage(png);
            if (url == null || url.isBlank()) throw new IllegalStateException();
            return new Draft(number, url);
        } catch (RuntimeException failure) {
            throw new CustomException(ReceiptErrorCode.SIGNATURE_FAILED);
        }
    }

    // User and store rows are locked by ReceiptRegisterService.
    @Transactional(propagation = Propagation.MANDATORY)
    public Reward grant(Receipt receipt, Draft draft) {
        Store store = receipt.getStore();
        Visits history = visits(receipt.getUser().getId(), store.getExternalPlaceId(), receipt.getPurchasedAt().toLocalDate());
        int visit = Math.toIntExact(history.days());
        if (history.alreadyGranted()) return new Reward(false, visit, null, false, null, null, null, null);
        int number = slot(++visit);
        var catalog = catalog(store.getExternalPlaceId(), true);
        Item item = catalog.get(number);
        var now = LocalDateTime.now(clock);
        if (item == null) {
            if (draft == null || draft.slot() != number) throw new CustomException(ReceiptErrorCode.SIGNATURE_FAILED);
            Design design = DESIGNS.get(number - 1);
            item = Item.signature(store, number, design.label(), design.category(), draft.url(), now);
            em.persist(item);
        }
        if (number == 1) store.initializeIcon(item.getImageUrl());
        UserItem copy = UserItem.fromReceipt(receipt, item, now);
        em.persist(copy);
        boolean first = UNLOCK_AT.contains(visit);
        return new Reward(true, visit, number, first, item.getId(), copy.getId(), item.getName(), item.getImageUrl());
    }
}
