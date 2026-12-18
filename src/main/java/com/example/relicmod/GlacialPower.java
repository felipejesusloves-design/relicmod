package com.example.relicmod;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;

public class GlacialPower extends RelicItem {

    private static final Set<BlockPos> TRAPPED_BLOCKS = new HashSet<>();
    private static final Map<UUID, Long> LAST_FREEZE_TIME = new HashMap<>();
    private static final long FREEZE_COOLDOWN = 1000;

    public GlacialPower(Settings settings) {
        super(settings, 80, 200);
    }

    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        UUID playerId = player.getUuid();
        ServerWorld world = player.getServerWorld();
        Vec3d pos = new Vec3d(player.getX(), player.getY(), player.getZ());

        // Névoa visual ao redor do jogador
        if (world.random.nextInt(5) == 0) {
            double offsetX = (world.random.nextDouble() - 0.5) * 2;
            double offsetZ = (world.random.nextDouble() - 0.5) * 2;
            world.spawnParticles(ParticleTypes.SNOWFLAKE,
                    player.getX() + offsetX, player.getY() + 1, player.getZ() + offsetZ,
                    1, 0, 0.1, 0, 0.01);
        }

        // Slow em inimigos próximos
        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity living)) continue;
            if (!living.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            if (entityPos.squaredDistanceTo(pos) <= 9.0) { // 3 blocos de raio
                living.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1, false, false));
            }
        }
    }

    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        long now = System.currentTimeMillis();

        Long lastTime = LAST_FREEZE_TIME.get(playerId);
        if (lastTime != null && (now - lastTime) < FREEZE_COOLDOWN) return false;
        LAST_FREEZE_TIME.put(playerId, now);

        Vec3d lookDir = player.getRotationVec(1.0f);
        Vec3d startPos = new Vec3d(player.getX(), player.getEyeY(), player.getZ());

        // Lança projétil de gelo
        for (int i = 0; i < 20; i++) {
            Vec3d currentPos = startPos.add(lookDir.multiply(i * 0.8));
            BlockPos blockPos = new BlockPos((int) currentPos.x, (int) currentPos.y, (int) currentPos.z);

            if (world.getBlockState(blockPos).isSolidBlock(world, blockPos)) {
                // Congela o bloco atingido
                freezeBlock(world, blockPos);
                break;
            }

            world.spawnParticles(ParticleTypes.SNOWFLAKE,
                    currentPos.x, currentPos.y, currentPos.z,
                    3, 0.05, 0.05, 0.05, 0.02);
        }

        return true;
    }

    @Override
    public boolean hasUltimate() {
        return true;
    }

    @Override
    protected boolean useUltimate(ServerPlayerEntity player, ServerWorld world, int energy) {
        Vec3d center = new Vec3d(player.getX(), player.getY(), player.getZ());
        double radius = 10.0;

        // Nevasca visual
        VFX.spawnBlizzardUltimate(world, center, radius);

        // Congela entidades na área
        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity living)) continue;
            if (!living.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            if (entityPos.squaredDistanceTo(center) <= radius * radius) {
                living.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 3, false, false));
                living.addStatusEffect(new StatusEffectInstance(ModEffects.FROZEN, 100, 0, false, false));

                world.spawnParticles(ParticleTypes.SNOWFLAKE,
                        entity.getX(), entity.getY() + 1, entity.getZ(),
                        20, 0.5, 0.5, 0.5, 0.1);
            }
        }

        return true;
    }

    /** Verifica se um bloco é gelo glacial */
    public static boolean isGlacialIce(BlockState state) {
        return state.isOf(Blocks.BLUE_ICE) || state.isOf(Blocks.PACKED_ICE);
    }

    /** Quebra o gelo e libera a entidade presa */
    public static void breakIceAndFree(ServerPlayerEntity player, World world, BlockPos pos) {
        if (!TRAPPED_BLOCKS.contains(pos)) return;

        TRAPPED_BLOCKS.remove(pos);
        world.setBlockState(pos, Blocks.AIR.getDefaultState());

        // Partículas de explosão de gelo
        ((ServerWorld) world).spawnParticles(ParticleTypes.EXPLOSION,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                10, 0.3, 0.3, 0.3, 0.1);

        // Dano ao quebrar
        List<Entity> entities = ((ServerWorld) world).getEntitiesByClass(Entity.class,
                net.minecraft.util.math.Box.of(new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), 2, 2, 2),
                e -> true);

        for (Entity e : entities) {
            if (e instanceof LivingEntity living && e != player) {
                living.damage((ServerWorld) world, world.getDamageSources().magic(), 4.0f);
                living.removeStatusEffect(ModEffects.FROZEN);
            }
        }
    }

    private void freezeBlock(ServerWorld world, BlockPos pos) {
        if (world.getBlockState(pos).isAir()) {
            world.setBlockState(pos, Blocks.BLUE_ICE.getDefaultState());
            TRAPPED_BLOCKS.add(pos);

            world.spawnParticles(ParticleTypes.SNOWFLAKE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    15, 0.3, 0.3, 0.3, 0.05);
        }
    }
}
