package org.example.dongnea.domain.room;

import jakarta.persistence.*;
import org.example.dongnea.domain.user.entity.User;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rooms")
class Room {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    User owner;

    @Column(nullable = false, length = 100)
    String name = "마이 룸 1";

    @Column(unique = true, length = 64)
    String shareToken;

    long visitCount;
    Long activePresetId;

    @ElementCollection
    @CollectionTable(name = "room_items", joinColumns = @JoinColumn(name = "room_id"),
            uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "user_item_id"}))
    @OrderBy("zIndex ASC, userItemId ASC")
    List<RoomPlacement> items = new ArrayList<>();

    protected Room() {}

    Room(User owner) {
        this.owner = owner;
    }
}
