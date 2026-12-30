package org.example.dongnea.domain.room;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

import static org.example.dongnea.domain.room.RoomDtos.*;

@Service
@Transactional
@RequiredArgsConstructor
class RoomService {
    private static final int LIMIT = 3;
    private final EntityManager em;
    private final RoomInventory inventory;
    private final Clock clock;
    private final ObjectMapper mapper;

    // Serialize first room creation and slot allocation for each owner.
    private Room mine(long uid) {
        User owner = em.find(User.class, uid, LockModeType.PESSIMISTIC_WRITE);
        if (owner == null) throw new CustomException(ErrorCode.NOT_FOUND);
        return em.createQuery("from Room r where r.owner.id = :uid", Room.class)
                .setParameter("uid", uid).setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().findFirst().orElseGet(() -> {
                    var room = new Room(owner);
                    em.persist(room);
                    return room;
                });
    }

    public MyRoom get(long uid) {
        return view(mine(uid));
    }

    public MyRoom save(long uid, Layout layout) {
        Room room = mine(uid);
        if (layout.name() != null) {
            if (layout.name().isBlank()) throw new CustomException(ErrorCode.BAD_REQUEST);
            room.name = layout.name().strip();
        }
        replace(room, layout.items(), null);
        return view(room);
    }

    private void replace(Room room, List<Position> positions, Long presetId) {
        inventory.validate(room.owner.getId(), positions);
        room.items.clear();
        positions.stream().sorted(Comparator.comparingInt(Position::zIndex).thenComparingLong(Position::userItemId))
                .map(RoomPlacement::new).forEach(room.items::add);
        room.activePresetId = presetId;
    }

    private List<Position> positions(Room room) {
        return room.items.stream().map(RoomPlacement::position).toList();
    }

    private List<Placed> render(List<Position> positions, Map<Long, Furniture> items) {
        return positions.stream().filter(p -> items.containsKey(p.userItemId()))
                .map(p -> new Placed(items.get(p.userItemId()), p)).toList();
    }

    private List<Placed> current(Room room) {
        var positions = positions(room);
        var ids = positions.stream().map(Position::userItemId).toList();
        return render(positions, inventory.lookup(room.owner.getId(), ids));
    }

    private MyRoom view(Room room) {
        User owner = room.owner;
        return new MyRoom(room.id, room.name, owner.getName(), owner.getProfileImageUrl(),
                owner.getTicketBalance(), room.visitCount, room.activePresetId, current(room));
    }

    public String share(long uid, boolean enabled) {
        Room room = mine(uid);
        if (!enabled) room.shareToken = null;
        else if (room.shareToken == null) room.shareToken = UUID.randomUUID().toString();
        return room.shareToken;
    }

    public SharedRoom shared(String token) {
        Room room = em.createQuery("from Room r where r.shareToken = :token", Room.class)
                .setParameter("token", token).setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().findFirst().orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
        var items = current(room).stream().map(placed -> {
            Position p = placed.position();
            return new PublicItem(placed.item(), p.positionX(), p.positionY(),
                    p.rotation(), p.scale(), p.zIndex(), p.flipped());
        }).toList();
        return new SharedRoom(room.name, room.owner.getName(), room.owner.getProfileImageUrl(),
                ++room.visitCount, items);
    }

    private List<RoomPreset> slots(Room room) {
        return em.createQuery("from RoomPreset p where p.room = :room order by p.slotNumber", RoomPreset.class)
                .setParameter("room", room).getResultList();
    }

    private RoomPreset preset(Room room, long id) {
        return slots(room).stream().filter(p -> p.id == id).findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    }

    private List<Position> snapshot(RoomPreset preset) {
        return Arrays.asList(mapper.readValue(preset.layoutData, Position[].class));
    }

    public Presets list(long uid) {
        Room room = mine(uid);
        var layouts = new LinkedHashMap<RoomPreset, List<Position>>();
        slots(room).forEach(p -> layouts.put(p, snapshot(p)));
        var ids = layouts.values().stream().flatMap(List::stream).map(Position::userItemId).distinct().toList();
        var items = inventory.lookup(uid, ids);
        return new Presets(LIMIT, layouts.entrySet().stream().map(entry -> {
            var p = entry.getKey();
            return new PresetView(p.id, p.slotNumber, p.name, p.id.equals(room.activePresetId),
                    p.savedAt, render(entry.getValue(), items));
        }).toList());
    }

    public PresetView create(long uid, String name) {
        Room room = mine(uid);
        var used = slots(room).stream().map(p -> p.slotNumber).toList();
        int slot = 1;
        while (used.contains(slot)) slot++;
        if (slot > LIMIT) throw new CustomException(ErrorCode.DUPLICATE_RESOURCE, "프리셋은 최대 3개까지 저장할 수 있습니다.");
        return capture(room, new RoomPreset(room, slot, name.strip()));
    }

    public PresetView overwrite(long uid, long id) {
        Room room = mine(uid);
        return capture(room, preset(room, id));
    }

    private PresetView capture(Room room, RoomPreset preset) {
        var layout = positions(room);
        inventory.validate(room.owner.getId(), layout);
        preset.layoutData = mapper.writeValueAsString(layout);
        preset.savedAt = LocalDateTime.now(clock);
        if (preset.id == null) em.persist(preset);
        room.activePresetId = preset.id;
        room.name = preset.name;
        return new PresetView(preset.id, preset.slotNumber, preset.name, true, preset.savedAt, current(room));
    }

    public MyRoom apply(long uid, long id) {
        Room room = mine(uid);
        RoomPreset preset = preset(room, id);
        replace(room, snapshot(preset), id);
        room.name = preset.name;
        return view(room);
    }

    public void rename(long uid, long id, String name) {
        Room room = mine(uid);
        RoomPreset preset = preset(room, id);
        preset.name = name.strip();
        if (preset.id.equals(room.activePresetId)) room.name = preset.name;
    }

    public void delete(long uid, long id) {
        Room room = mine(uid);
        RoomPreset preset = preset(room, id);
        if (preset.id.equals(room.activePresetId)) room.activePresetId = null;
        em.remove(preset);
    }
}
