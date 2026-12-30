package org.example.dongnea.domain.room;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "room_presets", uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "slot_number"}))
class RoomPreset {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id")
    Room room;
    @Column(name = "slot_number", nullable = false)
    int slotNumber;
    @Column(length = 100, nullable = false)
    String name;
    @Column(columnDefinition = "LONGTEXT", nullable = false)
    String layoutData;
    LocalDateTime savedAt;

    protected RoomPreset() {}

    RoomPreset(Room room, int slot, String name) {
        this.room = room;
        this.slotNumber = slot;
        this.name = name;
    }
}
