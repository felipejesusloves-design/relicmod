package com.example.relicmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class RelicMod implements ModInitializer {
    public static final String MOD_ID = "relicmod";

    @Override
    public void onInitialize() {
        ModItems.init();
        Relics.init();
        RelicData.init();
        ModEffects.init();
        ModDamage.init();
        RelicCommand.register();

        PayloadTypeRegistry.playC2S().register(UseAbilityPayload.ID, UseAbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GlacialHudPayload.ID, GlacialHudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CooldownHudPayload.ID, CooldownHudPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(UseAbilityPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            if (payload.isUltimate()) {
                RelicData.useUltimate(player);
            } else {
                RelicData.useStandard(player);
            }
        });

        // Tick loop para passivas e HUD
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

        // Gelo quebrável da Glacial (comentado por enquanto)
        /*
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            if (GlacialPower.isGlacialIce(world.getBlockState(pos).getBlock())) {
                GlacialPower.breakIceAndFree(sp, world, pos);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
        */
    }
}
