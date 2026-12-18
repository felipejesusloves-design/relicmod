package com.example.relicmod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class SwapperItem extends Item {

    public SwapperItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (!(user instanceof ServerPlayerEntity player)) {
            return TypedActionResult.pass(user.getStackInHand(hand));
        }

        ServerWorld serverWorld = (ServerWorld) world;
        String currentRelic = RelicData.getRelicId(player);

        // Troca entre Void e Shadow
        Item newRelic;
        if ("relicmod:void_relic".equals(currentRelic)) {
            newRelic = Relics.SHADOW_NEW;
        } else {
            newRelic = Relics.VOID;
        }

        // Efeito visual de vórtice roxo + anel dourado
        VFX.spawnTeleportVortex(serverWorld, 
                new net.minecraft.util.math.BlockPos(
                        (int) player.getX(), (int) player.getY(), (int) player.getZ()));

        // Troca a relíquia
        RelicData.changeRelic(player, (RelicItem) newRelic);

        // Remove o swapper do inventário
        user.getStackInHand(hand).decrement(1);

        player.sendMessage(net.minecraft.text.Text.literal("Relíquia trocada!"), true);

        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
