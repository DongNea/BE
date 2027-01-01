package org.example.dongnea.domain.gacha;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.broadcast.Broadcast;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import org.example.dongnea.domain.ticket.TicketTransaction;
import org.example.dongnea.domain.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.example.dongnea.domain.gacha.GachaDtos.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class GachaService {
    private static final int COST = 10;
    private static final long MACHINE = 1;
    private final EntityManager em;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    private List<Item> pool(long uid) {
        return em.createQuery("""
                select i from Item i where i.status = :active and i.itemType = :custom
                and i.gachaShared = true and i.creator.id <> :uid order by i.id
                """, Item.class).setParameter("active", Item.Status.ACTIVE)
                .setParameter("custom", Item.Type.CUSTOM).setParameter("uid", uid).getResultList();
    }

    public Catalog list(long uid) {
        User user = em.find(User.class, uid);
        if (user == null) throw new CustomException(ErrorCode.NOT_FOUND);
        var prizes = pool(uid).stream().map(Prize::of).toList();
        int balance = user.getTicketBalance();
        var machine = new Machine(MACHINE, "마이 아이템 가챠", COST, balance >= COST && !prizes.isEmpty(),
                prizes.isEmpty() ? 0 : 100.0 / prizes.size(), prizes);
        return new Catalog(balance, List.of(machine));
    }

    @Transactional
    public DrawResult draw(long uid, DrawRequest request) {
        // Lock before reading the idempotency key or balance, including concurrent retries.
        User user = em.find(User.class, uid, LockModeType.PESSIMISTIC_WRITE);
        if (user == null) throw new CustomException(ErrorCode.NOT_FOUND);
        String key = (request.requestId() == null ? UUID.randomUUID() : request.requestId()).toString();
        var previous = em.createQuery("""
                select u from UserItem u join fetch u.gachaRecord g join fetch u.item
                where g.user.id = :uid and g.requestId = :key
                """, UserItem.class).setParameter("uid", uid).setParameter("key", key).getResultList();
        if (!previous.isEmpty()) return result(previous.get(0));

        if (user.getTicketBalance() < COST) {
            throw new CustomException(GachaError.INSUFFICIENT_TICKETS,
                    "티켓이 부족합니다. 보유 " + user.getTicketBalance() + "장 / 필요 " + COST + "장");
        }
        var candidates = pool(uid);
        if (candidates.isEmpty()) throw new CustomException(GachaError.EMPTY_POOL);
        Item item = candidates.get(random.nextInt(candidates.size()));
        boolean first = em.createQuery("select count(u) from UserItem u where u.user = :user and u.item = :item", Long.class)
                .setParameter("user", user).setParameter("item", item).getSingleResult() == 0;

        user.spendTickets(COST);
        var draw = new GachaRecord(user, item, key, first, COST, LocalDateTime.now(clock));
        em.persist(draw);
        var copy = UserItem.fromDraw(draw);
        em.persist(copy);
        em.persist(new TicketTransaction(draw));
        em.persist(new Broadcast(copy, draw.getCreatedAt()));
        return result(copy);
    }

    public DrawResult get(long uid, long drawId) {
        return em.createQuery("""
                select u from UserItem u join fetch u.gachaRecord g join fetch u.item
                where g.user.id = :uid and g.id = :id
                """, UserItem.class).setParameter("uid", uid).setParameter("id", drawId)
                .getResultList().stream().findFirst().map(this::result)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    }

    private DrawResult result(UserItem copy) {
        GachaRecord draw = copy.getGachaRecord();
        return new DrawResult(draw.getId(), draw.getRequestId(), MACHINE, copy.getId(), Prize.of(copy.getItem()),
                draw.isFirstAcquisition(), draw.getCost(), draw.getBalanceAfter() + draw.getCost(),
                draw.getBalanceAfter(), draw.getCreatedAt());
    }
}
