package com.example.relicmod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class SwapperItem extends Item {

    public SwapperItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!(user instanceof ServerPlayerEntity player)) {
            return ActionResult.PASS;
        }

        ServerWorld serverWorld = (ServerWorld) world;
        String currentRelic = RelicData.getRelicId(player);

        Item newRelic;
        if ("relicmod:void_relic".equals(currentRelic)) {
            newRelic = Relics.SHADOW_NEW;
        } else {
            newRelic = Relics.VOID;
        }

        VFX.spawnTeleportVortex(serverWorld,
                new BlockPos((int) player.getX(), (int) player.getY(), (int) player.getZ()));

        RelicData.changeRelic(player, (RelicItem) newRelic);

        user.getStackInHand(hand).decrement(1);

        player.sendMessage(net.minecraft.text.Text.literal("Relíquia trocada!"), true);

        return ActionResult.SUCCESS;
    }
}
