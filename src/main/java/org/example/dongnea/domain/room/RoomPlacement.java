package org.example.dongnea.domain.room;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import org.example.dongnea.domain.room.RoomDtos.Position;

@Embeddable
class RoomPlacement {
    @Column(name = "user_item_id", nullable = false)
    long userItemId;
    @Column(precision = 10, scale = 4, nullable = false)
    BigDecimal positionX;
    @Column(precision = 10, scale = 4, nullable = false)
    BigDecimal positionY;
    int rotation;
    @Column(precision = 10, scale = 4, nullable = false)
    BigDecimal scale;
    int zIndex;
    boolean flipped;

    protected RoomPlacement() {}

    RoomPlacement(Position p) {
        userItemId = p.userItemId();
        positionX = p.positionX();
        positionY = p.positionY();
        rotation = p.rotation();
        scale = p.scale();
        zIndex = p.zIndex();
        flipped = p.flipped();
    }

    Position position() {
        return new Position(userItemId, positionX, positionY, rotation, scale, zIndex, flipped);
    }
}
