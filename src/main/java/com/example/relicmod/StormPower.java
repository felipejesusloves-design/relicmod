package com.example.relicmod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public class StormPower extends RelicItem {

    private static final Map<UUID, Integer> COMBO_COUNT = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT_TIME = new HashMap<>();
    private static final long COMBO_TIMEOUT = 3000;

    public StormPower(Settings settings) {
        super(settings, 60, 180);
    }

    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        UUID playerId = player.getUuid();
        ServerWorld world = (ServerWorld) player.getWorld();

        if (world.random.nextInt(10) == 0) {
            double offsetX = (world.random.nextDouble() - 0.5) * 1.5;
            double offsetZ = (world.random.nextDouble() - 0.5) * 1.5;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    player.getX() + offsetX, player.getY() + 1, player.getZ() + offsetZ,
                    1, 0, 0.05, 0, 0.01);
        }

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d playerPos = new Vec3d(player.getX(), player.getY() + 1, player.getZ());
            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            if (playerPos.squaredDistanceTo(entityPos) <= 16.0) {
                spawnLightningArcVec(world, playerPos, entityPos);
                break;
            }
        }

        Long lastHit = LAST_HIT_TIME.get(playerId);
        if (lastHit != null && (System.currentTimeMillis() - lastHit) > COMBO_TIMEOUT) {
            COMBO_COUNT.put(playerId, 0);
        }
    }

    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        Vec3d playerPos = new Vec3d(player.getX(), player.getY() + 1, player.getZ());

        Entity closestTarget = null;
        double closestDist = Double.MAX_VALUE;

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            double dist = playerPos.squaredDistanceTo(entityPos);
            if (dist < closestDist && dist <= 256.0) {
                closestDist = dist;
                closestTarget = entity;
            }
        }

        if (closestTarget == null) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo no alcance!"), true);
            return false;
        }

        Vec3d targetPos = new Vec3d(closestTarget.getX(), closestTarget.getY() + 1, closestTarget.getZ());
        spawnLightningArcVec(world, playerPos, targetPos);

        int combo = COMBO_COUNT.getOrDefault(playerId, 0);
        float damage = 4.0f + (combo * 1.5f);
        closestTarget.damage(world, world.getDamageSources().magic(), Math.min(damage, 15.0f));

        COMBO_COUNT.put(playerId, combo + 1);
        LAST_HIT_TIME.put(playerId, System.currentTimeMillis());

        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                closestTarget.getX(), closestTarget.getY() + 1, closestTarget.getZ(),
                10, 0.3, 0.3, 0.3, 0.1);

        return true;
    }

    @Override
    public boolean hasUltimate() {
        return true;
    }

    @Override
    protected boolean useUltimate(ServerPlayerEntity player, ServerWorld world, int energy) {
        Vec3d playerPos = new Vec3d(player.getX(), player.getY() + 1, player.getZ());

        List<Entity> targets = new ArrayList<>();
        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            if (playerPos.squaredDistanceTo(entityPos) <= 400.0) {
                targets.add(entity);
            }
        }

        if (targets.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo no alcance!"), true);
            return false;
        }

        for (Entity target : targets) {
            Vec3d targetPos = new Vec3d(target.getX(), target.getY() + 1, target.getZ());

            for (int wire = 0; wire < 3; wire++) {
                double offset = (wire - 1) * 0.3;
                Vec3d startOffset = playerPos.add(offset, 0, 0);
                Vec3d endOffset = targetPos.add(offset, 0, 0);
                spawnLightningArcVec(world, startOffset, endOffset);
            }

            target.damage(world, world.getDamageSources().magic(), 12.0f);

            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + 1, target.getZ(),
                    20, 0.5, 0.5, 0.5, 0.2);
        }

        COMBO_COUNT.put(player.getUuid(), 0);

        return true;
    }

    private static void spawnLightningArcVec(ServerWorld world, Vec3d start, Vec3d end) {
        int steps = 20;
        for (int i = 0; i <= steps; i++) {
            double ratio = (double) i / steps;
            double x = start.x + (end.x - start.x) * ratio + (world.random.nextDouble() - 0.5) * 0.5;
            double y = start.y + (end.y - start.y) * ratio + (world.random.nextDouble() - 0.5) * 0.5 + 1.0;
            double z = start.z + (end.z - start.z) * ratio + (world.random.nextDouble() - 0.5) * 0.5;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 2, 0.0, 0.0, 0.0, 0.0);
            if (i % 3 == 0) world.spawnParticles(ParticleTypes.FIREWORK, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        world.playSound(null, new BlockPos((int) end.x, (int) end.y, (int) end.z),
                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.8f, 1.2f);
    }
}
