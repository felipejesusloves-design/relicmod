package com.example.relicmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

public class RelicMod implements ModInitializer {
    public static final String MOD_ID = "relicmod";

    @Override
    public void onInitialize() {
        ModItems.init();
        Relics.init();
        VoidPower.registerDeathListener();
        RelicData.init();
        ModEffects.init();
        RelicCommand.register();

        PayloadTypeRegistry.playC2S().register(UseAbilityPayload.ID, UseAbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GlacialHudPayload.ID, GlacialHudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CooldownHudPayload.ID, CooldownHudPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(UseAbilityPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            if (payload.ultimate()) {
                RelicData.useUltimate(player);
            } else {
                RelicData.useStandard(player);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                RelicData.ensureRelic(p);
                if (RelicData.getRelicItem(p) instanceof RelicItem relic) {
                    int energy = EnergyData.get(p);
                    relic.applyPassive(p, energy);
                }
            }
            RelicItem.tickHud(server);
            cleanupDroppedRelics(server);
        });
    }

    /** Remove relíquias que estão soltas no chão (evita duplicata com o soulbound) */
    private static void cleanupDroppedRelics(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return; // Checa a cada 1 segundo
        for (ServerWorld world : server.getWorlds()) {
            for (net.minecraft.entity.Entity entity : world.iterateEntities()) {
                if (entity instanceof ItemEntity itemEntity) {
                    ItemStack stack = itemEntity.getStack();
                    if (stack.getItem() instanceof RelicItem) {
                        itemEntity.discard();
                    }
                }
            }
        }
    }
}
