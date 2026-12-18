package com.example.relicmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class Relics {

    public static final RegistryKey<Item> VOID_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(RelicMod.MOD_ID, "void_relic"));
    public static final Item VOID = new VoidPower(
            new Item.Settings().registryKey(VOID_KEY));

    public static final RegistryKey<Item> SHADOW_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(RelicMod.MOD_ID, "shadow_relic"));
    public static final Item SHADOW_NEW = new ShadowPower(
            new Item.Settings().registryKey(SHADOW_KEY));

    public static void init() {
        Registry.register(Registries.ITEM, VOID_KEY, VOID);
        Registry.register(Registries.ITEM, SHADOW_KEY, SHADOW_NEW);
    }
}
