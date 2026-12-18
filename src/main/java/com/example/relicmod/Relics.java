package com.example.relicmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class Relics {

    public static final Item VOID = new VoidPower(new Item.Settings());
    public static final Item SHADOW_NEW = new ShadowPower(new Item.Settings());

    public static void init() {
        Registry.register(Registries.ITEM, Identifier.of(RelicMod.MOD_ID, "void_relic"), VOID);
        Registry.register(Registries.ITEM, Identifier.of(RelicMod.MOD_ID, "shadow_relic"), SHADOW_NEW);
    }
}
