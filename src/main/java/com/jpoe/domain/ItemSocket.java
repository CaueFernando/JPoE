package com.jpoe.domain;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Single colored gem socket on an equippable Weapon or Armour, optionally linked to the next socket.
 */
@Data
@AllArgsConstructor
public class ItemSocket {
    private GemColor color;
    private Item socketedGem;
    private boolean linkedToNext;

    public boolean isEmpty() {
        return socketedGem == null;
    }

    public boolean acceptsGem(Item gem) {
        if (gem == null || !gem.isGem()) return false;
        return gem.getGemColor() == this.color;
    }

    public ItemSocket copyKeepingGem() {
        return new ItemSocket(this.color, this.socketedGem, this.linkedToNext);
    }
}
