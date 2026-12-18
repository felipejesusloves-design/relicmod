package com.example.relicmod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public class StormPower extends RelicItem {

    private static final Map<UUID, Integer> COMBO_COUNT = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT_TIME = new HashMap<>();
    private static final long COMBO_TIMEOUT = 3000; // 3 segundos sem hit reseta combo

    public StormPower(Settings settings) {
        super(settings, 60, 180);
    }

    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        UUID playerId = player.getUuid();
        ServerWorld world = player.getServerWorld();

        // Faíscas elétricas ao se mover
        if (world.random.nextInt(10) == 0) {
            double offsetX = (world.random.nextDouble() - 0.5) * 1.5;
            double offsetZ = (world.random.nextDouble() - 0.5) * 1.5;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    player.getX() + offsetX, player.getY() + 1, player.getZ() + offsetZ,
                    1, 0, 0.05, 0, 0.01);
        }

        // Arco elétrico passivo entre player e inimigo próximo
        Vec3d playerPos = new Vec3d(player.getX(), player.getY() + 1, player.getZ());
        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            if (playerPos.squaredDistanceTo(entityPos) <= 16.0) { // 4 blocos
                VFX.spawnLightningArc(world, playerPos, entityPos);
                break; // Só um arco por tick
            }
        }

        // Reseta combo se passou muito tempo
        Long lastHit = LAST_HIT_TIME.get(playerId);
        if (lastHit != null && (System.currentTimeMillis() - lastHit) > COMBO_TIMEOUT) {
            COMBO_COUNT.put(playerId, 0);
        }
    }

    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        Vec3d playerPos = new Vec3d(player.getX(), player.getY() + 1, player.getZ());

        // Chain lightning: encontra alvo mais próximo
        Entity closestTarget = null;
        double closestDist = Double.MAX_VALUE;

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            double dist = playerPos.squaredDistanceTo(entityPos);
            if (dist < closestDist && dist <= 256.0) { // 16 blocos
                closestDist = dist;
                closestTarget = entity;
            }
        }

        if (closestTarget == null) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo no alcance!"), true);
            return false;
        }

        Vec3d targetPos = new Vec3d(closestTarget.getX(), closestTarget.getY() + 1, closestTarget.getZ());

        // Raio horizontal serrilhado
        VFX.spawnLightningArc(world, playerPos, targetPos);

        // Dano baseado no combo
        int combo = COMBO_COUNT.getOrDefault(playerId, 0);
        float damage = 4.0f + (combo * 1.5f);
        closestTarget.damage(world, world.getDamageSources().magic(), Math.min(damage, 15.0f));

        // Atualiza combo
        COMBO_COUNT.put(playerId, combo + 1);
        LAST_HIT_TIME.put(playerId, System.currentTimeMillis());

        // Partículas de faísca no alvo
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

        // Relâmpago horizontal serrilhado atingindo todos os inimigos visíveis
        List<Entity> targets = new ArrayList<>();
        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!(entity instanceof LivingEntity)) continue;
            if (!entity.isAlive()) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY() + 1, entity.getZ());
            if (playerPos.squaredDistanceTo(entityPos) <= 400.0) { // 20 blocos
                targets.add(entity);
            }
        }

        if (targets.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo no alcance!"), true);
            return false;
        }

        // Cria múltiplos fios de relâmpago serrilhados
        for (Entity target : targets) {
            Vec3d targetPos = new Vec3d(target.getX(), target.getY() + 1, target.getZ());

            // 3 fios jagged paralelos
            for (int wire = 0; wire < 3; wire++) {
                double offset = (wire - 1) * 0.3;
                Vec3d startOffset = playerPos.add(offset, 0, 0);
                Vec3d endOffset = targetPos.add(offset, 0, 0);
                VFX.spawnLightningArc(world, startOffset, endOffset);
            }

            // Dano massivo
            target.damage(world, world.getDamageSources().magic(), 12.0f);

            // Sonic boom visual
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + 1, target.getZ(),
                    20, 0.5, 0.5, 0.5, 0.2);
        }

        // Reset combo após ultimate
        COMBO_COUNT.put(player.getUuid(), 0);

        return true;
    }
}
