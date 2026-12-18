package com.example.relicmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class ModItems {
    public static final RegistryKey<Item> SWAPPER_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(RelicMod.MOD_ID, "swapper"));
    public static final Item SWAPPER = new SwapperItem(
            new Item.Settings().registryKey(SWAPPER_KEY).maxCount(1));

    public static void init() {
        Registry.register(Registries.ITEM, SWAPPER_KEY, SWAPPER);
    }
}
