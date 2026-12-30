package org.example.dongnea.domain.broadcast;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.response.PageResponse;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem.AcquisitionType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BroadcastService {
    private final EntityManager em;

    public record News(long broadcastId, AcquisitionType type, String title, String message,
                       String nickname, long itemId, String itemName, String imageUrl,
                       Long storeId, String storeName, LocalDateTime createdAt) {}

    public record Latest(News latest) {}

    private static final String FILTER = """
            where i.status = :active and u.acquisitionType in :sources
            """;
    private static final List<AcquisitionType> SOURCES = List.of(
            AcquisitionType.RECEIPT, AcquisitionType.CUSTOM_GENERATION, AcquisitionType.GACHA);

    private List<News> fetch(int offset, int limit) {
        return em.createQuery("""
                select b from Broadcast b join fetch b.userItem u join fetch u.user
                join fetch u.item i left join fetch i.store
                """ + FILTER + " order by b.createdAt desc, b.id desc", Broadcast.class)
                .setParameter("active", Item.Status.ACTIVE).setParameter("sources", SOURCES)
                .setFirstResult(offset).setMaxResults(limit).getResultList().stream().map(this::news).toList();
    }

    public Latest latest() {
        return new Latest(fetch(0, 1).stream().findFirst().orElse(null));
    }

    public PageResponse<News> list(int page, int size) {
        long total = em.createQuery("select count(b) from Broadcast b join b.userItem u join u.item i " + FILTER,
                Long.class).setParameter("active", Item.Status.ACTIVE).setParameter("sources", SOURCES)
                .getSingleResult();
        var pageable = PageRequest.of(page, size);
        return PageResponse.from(new PageImpl<>(fetch(Math.toIntExact(pageable.getOffset()), size), pageable, total));
    }

    private News news(Broadcast broadcast) {
        var copy = broadcast.getUserItem();
        var item = copy.getItem();
        var type = copy.getAcquisitionType();
        String name = copy.getUser().getName();
        var store = type == AcquisitionType.RECEIPT ? item.getStore() : null;
        boolean created = type == AcquisitionType.CUSTOM_GENERATION;
        String source = type == AcquisitionType.GACHA ? "가챠에서 " :
                store == null ? "" : "[" + store.getName() + "]에서 ";
        String message = created ? name + "님이 마이 아이템 " + item.getName() + " 제작에 성공했어요!"
                : name + "님이 " + source + item.getName() + " 아이템을 획득했어요!";
        return new News(broadcast.getId(), type, created ? "마이 아이템 생성" : "아이템 획득",
                message, name, item.getId(), item.getName(), item.getImageUrl(),
                store == null ? null : store.getId(), store == null ? null : store.getName(), broadcast.getCreatedAt());
    }
}
