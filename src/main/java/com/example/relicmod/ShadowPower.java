package com.example.relicmod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public class ShadowPower extends RelicItem {
    
    private static final Map<UUID, List<CloneData>> ACTIVE_CLONES = new HashMap<>();
    private static final int CLONE_DURATION = 80;
    
    private static final Map<UUID, ProjectileData> ACTIVE_PROJECTILES = new HashMap<>();
    private static final int PROJECTILE_DURATION = 80;
    
    private static class CloneData {
        Vec3d position;
        Vec3d direction;
        int remainingTicks;
        
        CloneData(Vec3d pos, Vec3d dir) {
            this.position = pos;
            this.direction = dir;
            this.remainingTicks = CLONE_DURATION;
        }
    }
    
    private static class ProjectileData {
        Vec3d startPosition;
        Vec3d currentPosition;
        Vec3d direction;
        int remainingTicks;
        boolean active;
        
        ProjectileData(Vec3d start, Vec3d dir) {
            this.startPosition = start;
            this.currentPosition = start;
            this.direction = dir.normalize();
            this.remainingTicks = PROJECTILE_DURATION;
            this.active = true;
        }
    }
    
    public ShadowPower(Settings settings) {
        super(settings, 120, 300);
    }
    
    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        if (player.getHealth() <= 6.0f) {
            spawnClones(player);
        }
        updateClones(player);
        updateProjectiles(player);
    }
    
    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        
        if (ACTIVE_PROJECTILES.containsKey(playerId)) {
            ProjectileData proj = ACTIVE_PROJECTILES.get(playerId);
            if (proj.active && proj.remainingTicks > 0) {
                activateDash(player, world, proj);
                return true;
            }
        }
        
        Vec3d lookDir = player.getRotationVec(1.0f);
        Vec3d startPos = new Vec3d(player.getX(), player.getEyeY(), player.getZ());
        ACTIVE_PROJECTILES.put(playerId, new ProjectileData(startPos, lookDir));
        spawnPurpleParticles(world, startPos, 10);
        
        return true;
    }
    
    @Override
    public boolean hasUltimate() {
        return true;
    }
    
    @Override
    protected boolean useUltimate(ServerPlayerEntity player, ServerWorld world, int energy) {
        List<Entity> targets = new ArrayList<>();
        double range = 20.0;
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            double dist = entity.squaredDistanceTo(player);
            if (dist <= range * range) {
                if (entity instanceof LivingEntity) {
                    targets.add(entity);
                }
            }
        }
        
        if (targets.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo encontrado!"), true);
            return false;
        }
        
        executeExecution(player, world, targets);
        return true;
    }
    
    private void spawnClones(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        
        if (ACTIVE_CLONES.containsKey(playerId)) {
            List<CloneData> clones = ACTIVE_CLONES.get(playerId);
            if (!clones.isEmpty() && clones.get(0).remainingTicks > 0) return;
        }
        
        List<CloneData> clones = new ArrayList<>();
        Vec3d pos = new Vec3d(player.getX(), player.getY(), player.getZ());
        
        Vec3d[] directions = {
            new Vec3d(0, 0, 1),
            new Vec3d(0, 0, -1),
            new Vec3d(-1, 0, 0),
            new Vec3d(1, 0, 0)
        };
        
        Random rand = new Random();
        int playerDirection = rand.nextInt(4);
        
        for (int i = 0; i < 4; i++) {
            if (i == playerDirection) continue;
            Vec3d clonePos = pos.add(directions[i].multiply(2));
            clones.add(new CloneData(clonePos, directions[i]));
            VFX.spawnTeleportVortex((ServerWorld) player.getWorld(), clonePos, 0x9900FF);
        }
        
        ACTIVE_CLONES.put(playerId, clones);
    }
    
    private void updateClones(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        if (!ACTIVE_CLONES.containsKey(playerId)) return;
        
        List<CloneData> clones = ACTIVE_CLONES.get(playerId);
        clones.removeIf(clone -> {
            clone.remainingTicks--;
            if (clone.remainingTicks <= 0) {
                VFX.spawnTeleportVortex((ServerWorld) player.getWorld(), clone.position, 0x9900FF);
                return true;
            }
            clone.position = clone.position.add(clone.direction.multiply(0.1));
            ServerWorld world = (ServerWorld) player.getWorld();
            world.spawnParticles(ParticleTypes.PORTAL,
                clone.position.x, clone.position.y + 1, clone.position.z,
                3, 0.1, 0.1, 0.1, 0.05);
            return false;
        });
        
        if (clones.isEmpty()) ACTIVE_CLONES.remove(playerId);
    }
    
    private void updateProjectiles(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        if (!ACTIVE_PROJECTILES.containsKey(playerId)) return;
        
        ProjectileData proj = ACTIVE_PROJECTILES.get(playerId);
        if (!proj.active || proj.remainingTicks <= 0) {
            ACTIVE_PROJECTILES.remove(playerId);
            return;
        }
        
        proj.remainingTicks--;
        Vec3d newPos = proj.currentPosition.add(proj.direction.multiply(1.5));
        
        ServerWorld world = (ServerWorld) player.getWorld();
        BlockPos blockPos = new BlockPos((int)newPos.x, (int)newPos.y, (int)newPos.z);
        if (world.getBlockState(blockPos).isSolidBlock(world, blockPos)) {
            activateDash(player, world, proj);
            return;
        }
        
        proj.currentPosition = newPos;
        world.spawnParticles(ParticleTypes.DRAGON_BREATH,
            newPos.x, newPos.y, newPos.z, 2, 0.1, 0.1, 0.1, 0.02);
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            double dist = entity.squaredDistanceTo(newPos);
            if (dist < 1.0) {
                activateDash(player, world, proj);
                return;
            }
        }
    }
    
    private void activateDash(ServerPlayerEntity player, ServerWorld world, ProjectileData proj) {
        proj.active = false;
        Vec3d currentPos = proj.startPosition;
        Vec3d endPos = proj.currentPosition;
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            
            if (isOnPath(currentPos, endPos, entity.getPos(), 1.5)) {
                if (entity instanceof PlayerEntity) {
                    entity.damage(world, ModDamage.RELIC, 4.0f);
                } else if (entity instanceof LivingEntity) {
                    entity.damage(world, ModDamage.RELIC, 20.0f);
                }
                world.spawnParticles(ParticleTypes.SOUL,
                    entity.getX(), entity.getY() + 1, entity.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }
        
        player.teleport(endPos.x, endPos.y, endPos.z);
        VFX.spawnTeleportVortex(world, proj.startPosition, 0x9900FF);
        VFX.spawnTeleportVortex(world, endPos, 0x9900FF);
        ACTIVE_PROJECTILES.remove(player.getUuid());
    }
    
    private boolean isOnPath(Vec3d start, Vec3d end, Vec3d point, double tolerance) {
        Vec3d pathVector = end.subtract(start);
        Vec3d pointVector = point.subtract(start);
        double pathLength = pathVector.length();
        if (pathLength < 0.001) return false;
        
        double projection = pointVector.dotProduct(pathVector) / (pathLength * pathLength);
        if (projection < 0 || projection > 1) return false;
        
        Vec3d closestPoint = start.add(pathVector.multiply(projection));
        return closestPoint.distanceTo(point) <= tolerance;
    }
    
    private void spawnPurpleParticles(ServerWorld world, Vec3d pos, int count) {
        world.spawnParticles(ParticleTypes.DRAGON_BREATH,
            pos.x, pos.y, pos.z, count, 0.3, 0.3, 0.3, 0.1);
    }
    
    private void executeExecution(ServerPlayerEntity player, ServerWorld world, List<Entity> targets) {
        targets.sort((a, b) -> {
            float healthA = a instanceof LivingEntity ? ((LivingEntity)a).getHealth() : 20;
            float healthB = b instanceof LivingEntity ? ((LivingEntity)b).getHealth() : 20;
            return Float.compare(healthA, healthB);
        });
        
        float[] damageSequence = {6.0f, 4.0f, 1.0f, 1.0f, 1.0f};
        
        for (Entity target : targets) {
            Vec3d targetPos = target.getPos();
            for (int i = 0; i < 5; i++) {
                Vec3d teleportPos = targetPos.add(0, 1, 0);
                player.teleport(teleportPos.x, teleportPos.y, teleportPos.z);
                target.damage(world, ModDamage.RELIC, damageSequence[i]);
                world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    target.getX(), target.getY() + 1, target.getZ(), 15, 0.5, 0.5, 0.5, 0.1);
            }
            player.teleport(player.getX(), player.getY(), player.getZ());
        }
        
        VFX.spawnShadowCurse(world, player.getPos(), 2.0);
    }
}
