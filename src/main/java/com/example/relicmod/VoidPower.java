package com.example.relicmod;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;

public class VoidPower extends RelicItem {

    private static final Map<UUID, Float> ABSORPTION_HEARTS = new HashMap<>();
    private static final Set<UUID> KILLED_MOBS = new HashSet<>();
    private static final Map<UUID, Long> LAST_DRAIN_TIME = new HashMap<>();
    private static final long DRAIN_COOLDOWN = 2000;
    private static final Map<UUID, Long> LAST_PASSIVE_TIME = new HashMap<>();
    private static final long PASSIVE_COOLDOWN = 10000; // 10 segundos entre aplicações de absorção

    public VoidPower(Settings settings) {
        super(settings, 1200, 250); // 60s standard (era 5s), 12.5s ultimate
    }

    public static void registerDeathListener() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity player) {
                onMobKilled(player, entity);
            }
        });
    }

    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        UUID playerId = player.getUuid();

        // Só reaplica absorção se o efeito não estiver ativo ou estiver acabando (< 2s)
        if (ABSORPTION_HEARTS.containsKey(playerId)) {
            float hearts = ABSORPTION_HEARTS.get(playerId);
            if (hearts > 0) {
                StatusEffectInstance current = player.getStatusEffect(StatusEffects.ABSORPTION);
                if (current == null || current.getDuration() < 40) { // 40 ticks = 2 segundos
                    int absorptionHP = (int) (hearts * 2);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, absorptionHP - 1, false, false));
                }
            }
        }

        drainNearbyMobs(player);
    }

    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        double range = 5.0;
        float totalStolen = 0;
        int playersHit = 0;
        int mobsHit = 0;
        int bossesHit = 0;

        Vec3d playerPos = new Vec3d(player.getX(), player.getY(), player.getZ());

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            if (!(entity instanceof LivingEntity)) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            double dist = entityPos.squaredDistanceTo(playerPos);
            if (dist > range * range) continue;

            LivingEntity living = (LivingEntity) entity;
            float currentHealth = living.getHealth();
            if (currentHealth <= 0) continue;

            float stealAmount = currentHealth * 0.2f;
            entity.damage(world, world.getDamageSources().magic(), stealAmount);

            if (entity instanceof PlayerEntity) {
                playersHit++;
            } else if (isBoss(entity)) {
                bossesHit++;
            } else {
                mobsHit++;
            }
            totalStolen += stealAmount;

            world.spawnParticles(ParticleTypes.SOUL,
                    entity.getX(), entity.getY() + 1, entity.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
        }

        if (totalStolen > 0) {
            float heartsGained = 0;
            heartsGained += playersHit * 1.0f;
            heartsGained += mobsHit * 0.5f;
            heartsGained += bossesHit * 10.0f;
            addAbsorptionHearts(playerId, heartsGained);

            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    player.getX(), player.getY() + 1, player.getZ(), 20, 0.5, 0.5, 0.5, 0.1);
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
        double radius = 15.0;
        List<Entity> affectedEntities = new ArrayList<>();

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            double dist = entityPos.squaredDistanceTo(center);
            if (dist <= radius * radius) {
                affectedEntities.add(entity);
            }
        }

        if (affectedEntities.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhuma entidade na área!"), true);
            return false;
        }

        suckEntities(world, affectedEntities, center, radius);

        world.createExplosion(null, center.x, center.y, center.z,
                4.0f, false, World.ExplosionSourceType.MOB);

        for (int i = 0; i < 50; i++) {
            double angle = Math.random() * Math.PI * 2;
            double speed = Math.random() * 2;
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            world.spawnParticles(ParticleTypes.PORTAL,
                    center.x, center.y + 1, center.z, 1, vx, 0.5, vz, 0.1);
        }

        return true;
    }

    public static void onMobKilled(ServerPlayerEntity player, Entity killedEntity) {
        UUID playerId = player.getUuid();
        UUID mobId = killedEntity.getUuid();

        if (KILLED_MOBS.contains(mobId)) return;
        KILLED_MOBS.add(mobId);

        if (KILLED_MOBS.size() > 100) {
            Iterator<UUID> it = KILLED_MOBS.iterator();
            for (int i = 0; i < 50 && it.hasNext(); i++) {
                it.next();
                it.remove();
            }
        }

        float maxHealth = killedEntity instanceof LivingEntity ?
                ((LivingEntity) killedEntity).getMaxHealth() : 20;

        float heartsGained = calculateHeartsFromHealth(maxHealth, killedEntity);

        if (heartsGained > 0) {
            addAbsorptionHearts(playerId, heartsGained);
            ServerWorld world = player.getEntityWorld();
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    player.getX(), player.getY() + 1, player.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
        }
    }

    private static float calculateHeartsFromHealth(float maxHealth, Entity entity) {
        if (isBoss(entity)) return 10.0f;
        if (entity instanceof PlayerEntity) return 5.0f;
        if (maxHealth < 20) return 0;
        int hearts = (int) ((maxHealth - 10) / 10);
        return Math.min(hearts, 5);
    }

    private static void addAbsorptionHearts(UUID playerId, float hearts) {
        float current = ABSORPTION_HEARTS.getOrDefault(playerId, 0f);
        float newValue = Math.min(current + hearts, 10); // Limite de 10 corações (era 20)
        ABSORPTION_HEARTS.put(playerId, newValue);
    }

    public static void clearAbsorption(UUID playerId) {
        ABSORPTION_HEARTS.remove(playerId);
    }

    private static boolean isBoss(Entity entity) {
        String type = entity.getType().toString();
        return type.contains("ender_dragon") ||
                type.contains("wither") ||
                type.contains("warden") ||
                type.contains("elder_guardian");
    }

    private void drainNearbyMobs(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        long now = System.currentTimeMillis();
        Long lastTime = LAST_DRAIN_TIME.get(playerId);
        if (lastTime != null && (now - lastTime) < DRAIN_COOLDOWN) return;
        LAST_DRAIN_TIME.put(playerId, now);

        ServerWorld world = player.getEntityWorld();
        double range = 3.0;
        Vec3d playerPos = new Vec3d(player.getX(), player.getY(), player.getZ());

        for (Entity entity : world.iterateEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            if (!(entity instanceof LivingEntity)) continue;

            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            double dist = entityPos.squaredDistanceTo(playerPos);
            if (dist > range * range) continue;

            entity.damage(world, world.getDamageSources().magic(), 1.0f);
            world.spawnParticles(ParticleTypes.SOUL,
                    entity.getX(), entity.getY() + 1, entity.getZ(), 3, 0.2, 0.2, 0.2, 0.03);
        }
    }

    private void suckEntities(ServerWorld world, List<Entity> entities, Vec3d center, double radius) {
        for (int step = 0; step < 20; step++) {
            for (Entity entity : entities) {
                if (!entity.isAlive()) continue;
                Vec3d pos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
                Vec3d direction = center.subtract(pos).normalize();
                double pullStrength = 0.5 * (1.0 - (pos.distanceTo(center) / radius));
                Vec3d newPos = pos.add(direction.multiply(pullStrength));
                entity.teleport(world, newPos.x, newPos.y, newPos.z, java.util.Set.of(), 0f, 0f, true);
                world.spawnParticles(ParticleTypes.PORTAL,
                        entity.getX(), entity.getY() + 1, entity.getZ(), 2, 0.1, 0.1, 0.1, 0.05);
            }
        }
    }
}
