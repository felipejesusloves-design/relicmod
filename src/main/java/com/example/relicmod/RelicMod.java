package com.example.relicmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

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
            // Verificar o campo/método correto do payload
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
        });
    }
}
