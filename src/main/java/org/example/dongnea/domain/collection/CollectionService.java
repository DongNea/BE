package org.example.dongnea.domain.collection;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.common.response.PageResponse;
import org.example.dongnea.domain.item.entity.Item.Category;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.example.dongnea.domain.collection.CollectionResponse.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollectionService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final ObjectMapper mapper;

    // Aggregate before joining stores so duplicate acquisitions never duplicate cards.
    private static final String OWNED = """
            FROM items i
            JOIN (
                SELECT item_id, MIN(acquired_at) AS first_at, MAX(acquired_at) AS last_at,
                       COUNT(*) AS copies,
                       SUM(CASE WHEN acquisition_type = 'GACHA' THEN 1 ELSE 0 END) AS draws
                FROM user_items WHERE user_id = :uid GROUP BY item_id
            ) a ON a.item_id = i.id
            LEFT JOIN store s ON s.store_id = i.store_id
            WHERE i.status = 'ACTIVE'
            """;

    public PageResponse<Card> list(long userId, Category category, Source source,
                                   Order sort, int page, int size) {
        var params = new HashMap<String, Object>();
        params.put("uid", userId);
        String from = OWNED;
        if (category != null) {
            from += " AND i.category = :category";
            params.put("category", category.name());
        }
        from += switch (source) {
            case ALL -> "";
            case CUSTOM -> " AND i.item_type = 'CUSTOM'";
            case SIGNATURE -> " AND i.item_type = 'SIGNATURE' AND a.draws < a.copies";
            case GACHA -> " AND a.draws > 0";
        };
        long count = jdbc.queryForObject("SELECT COUNT(*) " + from, params, Long.class);
        var pageable = PageRequest.of(page, size);
        params.put("size", size);
        params.put("offset", pageable.getOffset());
        var cutoff = LocalDateTime.now(clock).minusDays(1);
        String order = sort == Order.LATEST ? " DESC" : " ASC";
        var cards = jdbc.query("""
                SELECT i.id, i.name, i.image_url, i.category, i.item_type,
                       s.name AS store_name, a.first_at, a.last_at
                """ + from + " ORDER BY a.first_at" + order + ", i.id" + order
                + " LIMIT :size OFFSET :offset", params, (rs, row) -> {
            var first = rs.getObject("first_at", LocalDateTime.class);
            return new Card(rs.getLong("id"), rs.getString("name"), rs.getString("image_url"),
                    rs.getString("category"), rs.getString("item_type"), rs.getString("store_name"),
                    first, rs.getObject("last_at", LocalDateTime.class), first.isAfter(cutoff));
        });
        return PageResponse.from(new PageImpl<>(cards, pageable, count));
    }

    public Summary summary(long userId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS total, COUNT(a.item_id) AS collected
                FROM items i
                LEFT JOIN (SELECT DISTINCT item_id FROM user_items WHERE user_id = :uid) a
                    ON a.item_id = i.id
                WHERE i.status = 'ACTIVE'
                  AND (i.item_type = 'SIGNATURE' OR i.creator_id = :uid OR a.item_id IS NOT NULL)
                """, Map.of("uid", userId), (rs, row) -> {
            long total = rs.getLong("total");
            long collected = rs.getLong("collected");
            return new Summary(collected, total, total == 0 ? 0 : Math.round(10000.0 * collected / total) / 100.0);
        });
    }

    public Detail detail(long userId, long itemId) {
        var params = Map.of("uid", userId, "item", itemId);
        var detail = jdbc.query("""
                SELECT i.id, i.name, i.image_url, i.category, i.item_type, i.description,
                       s.store_id AS store_id, s.name AS store_name, s.address, a.first_at, a.copies
                """ + OWNED + " AND i.id = :item", params, (rs, row) -> {
            Long storeId = rs.getObject("store_id", Long.class);
            StoreInfo store = storeId == null ? null : new StoreInfo(storeId,
                    rs.getString("store_name"), rs.getString("address"));
            return new Detail(itemId, rs.getString("name"), rs.getString("image_url"),
                    rs.getString("category"), rs.getString("item_type"), rs.getString("description"),
                    store, rs.getObject("first_at", LocalDateTime.class), rs.getLong("copies"),
                    new Visits(0, null), List.of());
        }).stream().findFirst().orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        if (detail.store() == null) return detail;
        long storeId = detail.store().storeId();
        var visits = jdbc.queryForObject("""
                SELECT COUNT(*) AS visits, MAX(purchased_at) AS latest FROM receipt
                WHERE user_id = :uid AND store_id = :store
                """, Map.of("uid", userId, "store", storeId), (rs, row) ->
                new Visits(rs.getLong("visits"), rs.getObject("latest", LocalDateTime.class)));
        return new Detail(itemId, detail.name(), detail.imageUrl(), detail.category(), detail.itemType(),
                detail.description(), detail.store(), detail.firstAcquiredAt(), detail.ownedCount(),
                visits, topKeywords(storeId));
    }

    private List<String> topKeywords(long storeId) {
        var reviews = jdbc.queryForList("""
                SELECT v.keywords FROM review v JOIN receipt r ON r.receipt_id = v.receipt_id
                WHERE r.store_id = :store AND v.keywords IS NOT NULL
                """, Map.of("store", storeId), String.class);
        return reviews.stream().flatMap(json -> mapper.readTree(json).valueStream())
                .filter(node -> node.isString()).map(node -> node.asString())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(3).map(Map.Entry::getKey).toList();
    }
}
