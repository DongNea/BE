package org.example.dongnea.domain.item.custom;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import org.example.dongnea.domain.ticket.TicketTransaction;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.example.dongnea.domain.item.custom.CustomDtos.*;

@Service
@RequiredArgsConstructor
@Transactional
class CustomItemService {
    static final int COST = 20;
    static final int RETRIES = 3;
    private final EntityManager em;
    private final Clock clock;
    private final ObjectMapper json;
    private final UserRepository users;
    private final CustomImageClient images;

    private User lock(Long uid) {
        return users.findByIdForUpdate(uid).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    }

    private Optional<GenerationRequest> find(Long uid, UUID key) {
        return em.createQuery("from GenerationRequest r where r.user.id = :uid and r.key = :key", GenerationRequest.class)
                .setParameter("uid", uid).setParameter("key", key.toString()).getResultList().stream().findFirst();
    }

    private GenerationRequest require(Long uid, UUID key) {
        return find(uid, key).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Options options(Long uid) {
        var user = users.findById(uid).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
        return new Options(COST, RETRIES, user.getTicketBalance(), List.of(Material.values()),
                List.of(Mood.values()), List.of(Theme.values()));
    }

    @Transactional(readOnly = true)
    public Result get(Long uid, UUID key) {
        var r = require(uid, key);
        return r.result(r.user);
    }

    public Result generate(Long uid, Order order) {
        var user = lock(uid);
        var existing = find(uid, order.requestId());
        if (existing.isPresent()) return existing.get().result(user);
        if (user.getTicketBalance() < COST) throw new CustomException(CustomError.BALANCE);
        if (!images.configured()) throw new CustomException(CustomError.UNAVAILABLE);
        var now = LocalDateTime.now(clock);
        var r = new GenerationRequest(user, order, json.writeValueAsString(order), now);
        em.persist(r);
        user.spendTickets(COST);
        em.persist(new TicketTransaction(user, r.id, -COST, now));
        return r.result(user);
    }

    public Result regenerate(Long uid, UUID key, int expectedCount) {
        var user = lock(uid);
        var r = require(uid, key);
        if (r.status != Status.PREVIEW || r.regenerationCount != expectedCount)
            throw new CustomException(CustomError.STATE);
        if (r.regenerationCount >= RETRIES) throw new CustomException(CustomError.LIMIT);
        if (!images.configured()) throw new CustomException(CustomError.UNAVAILABLE);
        r.status = Status.PENDING;
        r.lastGenerationFailed = false;
        r.updatedAt = LocalDateTime.now(clock);
        return r.result(user);
    }

    public Result confirm(Long uid, UUID key, Confirm body) {
        var user = lock(uid);
        var r = require(uid, key);
        if (r.status == Status.CONFIRMED) return r.result(user);
        if (r.status != Status.PREVIEW) throw new CustomException(CustomError.STATE);
        var order = json.readValue(r.orderJson, Order.class);
        if (body.name() != null && !body.name().isBlank()) r.name = body.name().strip();
        r.shareInGacha = Boolean.TRUE.equals(body.shareInGacha());
        r.updatedAt = LocalDateTime.now(clock);
        Item item = Item.custom(user, r.name, r.description, r.previewImageUrl, order.category(),
                r.shareInGacha, r.updatedAt);
        em.persist(item);
        var copy = UserItem.fromCustom(item, r.updatedAt);
        em.persist(copy);
        r.itemId = item.getId();
        r.userItemId = copy.getId();
        r.status = Status.CONFIRMED;
        return r.result(user);
    }

    record Job(Long id, Long uid, String orderJson, int attempt, boolean expired) {}

    // Claim one persisted job. Network I/O runs after this transaction commits.
    public Optional<Job> claim() {
        var now = LocalDateTime.now(clock);
        return em.createQuery("""
                from GenerationRequest r where r.status = :pending
                or (r.status = :running and r.updatedAt < :cutoff) order by r.updatedAt, r.id
                """, GenerationRequest.class)
                .setParameter("pending", Status.PENDING).setParameter("running", Status.GENERATING)
                .setParameter("cutoff", now.minusMinutes(10)).setMaxResults(1)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList().stream().findFirst().map(r -> {
                    boolean expired = r.status == Status.GENERATING;
                    r.status = Status.GENERATING;
                    r.updatedAt = now;
                    return new Job(r.id, r.user.getId(), r.orderJson, ++r.attempt, expired);
                });
    }

    // Return only the obsolete image for deletion after commit.
    public String finish(Job job, String url) {
        var owner = users.findByIdForUpdate(job.uid());
        if (owner.isEmpty()) return url;
        var r = em.find(GenerationRequest.class, job.id(), LockModeType.PESSIMISTIC_WRITE);
        if (r == null || r.status != Status.GENERATING || job.attempt() != r.attempt) return url;
        r.updatedAt = LocalDateTime.now(clock);
        var old = r.previewImageUrl;
        r.lastGenerationFailed = url == null;
        if (url == null && old == null) {
            r.status = Status.FAILED;
            owner.get().addTickets(COST);
            em.persist(new TicketTransaction(owner.get(), r.id, COST, r.updatedAt));
            return null;
        }
        r.status = Status.PREVIEW;
        if (url == null) return null;
        if (old != null) r.regenerationCount++;
        r.previewImageUrl = url;
        return url.equals(old) ? null : old;
    }
}
