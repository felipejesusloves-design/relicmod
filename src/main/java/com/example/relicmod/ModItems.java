package com.example.relicmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModItems {
    public static final Item SWAPPER = new SwapperItem(new Item.Settings().maxCount(1));

    public static void init() {
        Registry.register(Registries.ITEM, Identifier.of(RelicMod.MOD_ID, "swapper"), SWAPPER);
    }
}
