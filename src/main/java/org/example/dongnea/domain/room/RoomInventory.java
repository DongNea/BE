package org.example.dongnea.domain.room;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static org.example.dongnea.domain.room.RoomDtos.*;

@Service
@RequiredArgsConstructor
class RoomInventory {
    private final EntityManager em;

    @Transactional(readOnly = true)
    public List<Owned> owned(long uid, Item.Category category, Item.Type type, Sort sort) {
        var placed = new HashSet<>(em.createQuery("""
                select p.userItemId from Room r join r.items p where r.owner.id = :uid
                """, Long.class).setParameter("uid", uid).getResultList());
        String direction = sort == Sort.LATEST ? " desc" : " asc";
        var copies = em.createQuery("""
                select u from UserItem u join fetch u.item i
                where u.user.id = :uid and i.status = :active
                and (:category is null or i.category = :category)
                and (:type is null or i.itemType = :type)
                order by u.acquiredAt
                """ + direction + ", u.id" + direction, UserItem.class)
                .setParameter("uid", uid).setParameter("active", Item.Status.ACTIVE)
                .setParameter("category", category).setParameter("type", type).getResultList();
        var groups = copies.stream().collect(Collectors.groupingBy(
                u -> u.getItem().getId(), LinkedHashMap::new, Collectors.toList()));
        return groups.values().stream().map(group -> {
            var ids = group.stream().map(UserItem::getId).collect(Collectors.partitioningBy(placed::contains));
            return new Owned(furniture(group.get(0).getItem()), group.size(), ids.get(true).size(),
                    ids.get(false), ids.get(true));
        }).toList();
    }

    Map<Long, Furniture> lookup(long uid, Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return em.createQuery("""
                select u from UserItem u join fetch u.item i
                where u.user.id = :uid and u.id in :ids and i.status = :active
                """, UserItem.class).setParameter("uid", uid).setParameter("ids", ids)
                .setParameter("active", Item.Status.ACTIVE).getResultList().stream()
                .collect(Collectors.toMap(UserItem::getId, u -> furniture(u.getItem())));
    }

    void validate(long uid, List<Position> items) {
        var ids = items.stream().map(Position::userItemId).collect(Collectors.toSet());
        if (ids.size() != items.size()) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "같은 보유 아이템을 중복 배치할 수 없습니다.");
        }
        if (lookup(uid, ids).size() != ids.size()) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "보유 중인 활성 아이템만 배치할 수 있습니다.");
        }
    }

    private Furniture furniture(Item item) {
        return new Furniture(item.getId(), item.getName(), item.getImageUrl(), item.getCategory(), item.getItemType());
    }
}
