package com.pryuan.mcslime.item;

import com.pryuan.mcslime.slime.FashionAccessory;
import net.minecraft.world.item.Item;

public class FashionAccessoryItem extends Item {
    private final FashionAccessory accessory;

    public FashionAccessoryItem(FashionAccessory accessory, Properties properties) {
        super(properties.stacksTo(16));
        this.accessory = accessory;
    }

    public FashionAccessory getAccessory() {
        return accessory;
    }
}
