package com.example.relicmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public class Relics {
    // Relíquias originais (comentadas por enquanto)
    // public static final Item IGNEOUS = new IgneousPower(new Item.Settings());
    // public static final Item GLACIAL = new GlacialPower(new Item.Settings());
    // public static final Item SHADOW = new ShadowStun(new Item.Settings());
    // public static final Item STORM = new StormPower(new Item.Settings());
    
    // Novas relíquias
    public static final Item VOID = new VoidPower(new Item.Settings());
    public static final Item SHADOW_NEW = new ShadowPower(new Item.Settings());
    
    public static void init() {
        // Registro das novas relíquias
        register("void_relic", VOID);
        register("shadow_relic", SHADOW_NEW);
        
        // Descomente quando recriar as outras:
        // register("igneous_relic", IGNEOUS);
        // register("glacial_relic", GLACIAL);
        // register("shadow_old_relic", SHADOW);
        // register("storm_relic", STORM);
    }
    
    private static void register(String id, Item item) {
        Registries.register(Registries.ITEM, Identifier.of(RelicMod.MOD_ID, id), item);
    }
}
