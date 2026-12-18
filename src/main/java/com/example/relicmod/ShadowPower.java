package com.example.relicmod;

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

public class ShadowPower extends RelicItem {
    
    // Sistema de clones fantasma
    private static final Map<UUID, List<CloneData>> ACTIVE_CLONES = new HashMap<>();
    private static final int CLONE_DURATION = 80; // 4 segundos (20 ticks/s)
    
    // Sistema do projétil roxo
    private static final Map<UUID, ProjectileData> ACTIVE_PROJECTILES = new HashMap<>();
    private static final int PROJECTILE_DURATION = 80; // 4 segundos
    
    // Dados do clone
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
    
    // Dados do projétil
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
        super(settings, 120, 300); // 6s standard, 15s ultimate
    }
    
    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        // Verifica se tem 3 corações ou menos (6 HP)
        if (player.getHealth() <= 6.0f) {
            spawnClones(player);
        }
        
        // Atualiza clones existentes
        updateClones(player);
        
        // Atualiza projéteis existentes
        updateProjectiles(player);
    }
    
    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        
        // Se já tem um projétil ativo, ativa o dash
        if (ACTIVE_PROJECTILES.containsKey(playerId)) {
            ProjectileData proj = ACTIVE_PROJECTILES.get(playerId);
            if (proj.active && proj.remainingTicks > 0) {
                activateDash(player, world, proj);
                return true;
            }
        }
        
        // Cria novo projétil
        Vec3d lookDir = player.getRotationVec(1.0f);
        Vec3d startPos = new Vec3d(player.getX(), player.getEyeY(), player.getZ());
        
        ACTIVE_PROJECTILES.put(playerId, new ProjectileData(startPos, lookDir));
        
        // Partículas iniciais
        spawnPurpleParticles(world, startPos, 10);
        
        return true;
    }
    
    @Override
    public boolean hasUltimate() {
        return true;
    }
    
    @Override
    protected boolean useUltimate(ServerPlayerEntity player, ServerWorld world, int energy) {
        // Encontra todos os alvos próximos (mobs, players, armor stands)
        List<Entity> targets = new ArrayList<>();
        
        double range = 20.0;
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            
            double dist = entity.squaredDistanceTo(player);
            if (dist <= range * range) {
                if (entity instanceof LivingEntity || entity.getType().toString().contains("armor_stand")) {
                    targets.add(entity);
                }
            }
        }
        
        if (targets.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhum alvo encontrado!"), true);
            return false;
        }
        
        // Executa a sequência de teleporte entre alvos
        executeExecution(player, world, targets);
        
        return true;
    }
    
    // ---------- Lógica dos Clones ----------
    
    private void spawnClones(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        
        // Só spawna se não tiver clones ativos
        if (ACTIVE_CLONES.containsKey(playerId)) {
            List<CloneData> clones = ACTIVE_CLONES.get(playerId);
            if (!clones.isEmpty() && clones.get(0).remainingTicks > 0) {
                return;
            }
        }
        
        List<CloneData> clones = new ArrayList<>();
        Vec3d pos = new Vec3d(player.getX(), player.getY(), player.getZ());
        
        // 4 direções: Norte, Sul, Oeste, Leste
        Vec3d[] directions = {
            new Vec3d(0, 0, 1),   // Sul
            new Vec3d(0, 0, -1),  // Norte
            new Vec3d(-1, 0, 0),  // Oeste
            new Vec3d(1, 0, 0)    // Leste
        };
        
        // Escolhe aleatoriamente qual direção o player original vai
        Random rand = new Random();
        int playerDirection = rand.nextInt(4);
        
        // Cria 3 clones nas outras 3 direções
        for (int i = 0; i < 4; i++) {
            if (i == playerDirection) continue; // Pula a direção do player
            
            Vec3d clonePos = pos.add(directions[i].multiply(2));
            clones.add(new CloneData(clonePos, directions[i]));
            
            // Partículas de spawn do clone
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
                // Remove clone com partículas
                VFX.spawnTeleportVortex((ServerWorld) player.getWorld(), clone.position, 0x9900FF);
                return true;
            }
            
            // Move clone na sua direção
            clone.position = clone.position.add(clone.direction.multiply(0.1));
            
            // Spawna partículas de rastro
            ServerWorld world = (ServerWorld) player.getWorld();
            world.spawnParticles(ParticleTypes.PORTAL, 
                clone.position.x, clone.position.y + 1, clone.position.z,
                3, 0.1, 0.1, 0.1, 0.05);
            
            return false;
        });
        
        if (clones.isEmpty()) {
            ACTIVE_CLONES.remove(playerId);
        }
    }
    
    // ---------- Lógica do Projétil ----------
    
    private void updateProjectiles(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        
        if (!ACTIVE_PROJECTILES.containsKey(playerId)) return;
        
        ProjectileData proj = ACTIVE_PROJECTILES.get(playerId);
        
        if (!proj.active || proj.remainingTicks <= 0) {
            ACTIVE_PROJECTILES.remove(playerId);
            return;
        }
        
        proj.remainingTicks--;
        
        // Move o projétil
        Vec3d newPos = proj.currentPosition.add(proj.direction.multiply(1.5));
        
        // Verifica colisão com bloco sólido
        ServerWorld world = (ServerWorld) player.getWorld();
        if (world.getBlockState(new BlockPos((int)newPos.x, (int)newPos.y, (int)newPos.z)).isSolidBlock(world, new BlockPos((int)newPos.x, (int)newPos.y, (int)newPos.z))) {
            // Colidiu com bloco - ativa dash automaticamente
            activateDash(player, world, proj);
            return;
        }
        
        proj.currentPosition = newPos;
        
        // Partículas de rastro roxo
        world.spawnParticles(ParticleTypes.DRAGON_BREATH,
            newPos.x, newPos.y, newPos.z,
            2, 0.1, 0.1, 0.1, 0.02);
        
        // Verifica colisão com entidades
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            
            double dist = entity.squaredDistanceTo(newPos);
            if (dist < 1.0) {
                // Acertou entidade - ativa dash
                activateDash(player, world, proj);
                return;
            }
        }
    }
    
    private void activateDash(ServerPlayerEntity player, ServerWorld world, ProjectileData proj) {
        proj.active = false;
        
        // Calcula distância do dash
        double distance = proj.currentPosition.distanceTo(proj.startPosition);
        Vec3d dashDirection = proj.direction;
        
        // Dash ao longo do rastro
        Vec3d currentPos = proj.startPosition;
        Vec3d endPos = proj.currentPosition;
        
        // Dano aos players no caminho (2 corações = 4 HP)
        // Dano aos mobs no caminho (10 corações = 20 HP)
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            
            // Verifica se entidade está no caminho do dash
            if (isOnPath(currentPos, endPos, entity.getPos(), 1.5)) {
                if (entity instanceof PlayerEntity) {
                    entity.damage(world, ModDamage.RELIC, 4.0f);
                } else if (entity instanceof LivingEntity) {
                    entity.damage(world, ModDamage.RELIC, 20.0f);
                }
                
                // Partículas de impacto
                world.spawnParticles(ParticleTypes.SOUL,
                    entity.getX(), entity.getY() + 1, entity.getZ(),
                    10, 0.3, 0.3, 0.3, 0.1);
            }
        }
        
        // Teleporta o player para o final do rastro
        player.teleport(endPos.x, endPos.y, endPos.z);
        
        // Efeito visual de dash
        VFX.spawnTeleportVortex(world, proj.startPosition, 0x9900FF);
        VFX.spawnTeleportVortex(world, endPos, 0x9900FF);
        
        // Limpa o projétil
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
            pos.x, pos.y, pos.z,
            count, 0.3, 0.3, 0.3, 0.1);
    }
    
    // ---------- Lógica da Ultimate "Execução" ----------
    
    private void executeExecution(ServerPlayerEntity player, ServerWorld world, List<Entity> targets) {
        // Ordena alvos por vida (menor vida primeiro)
        targets.sort((a, b) -> {
            float healthA = a instanceof LivingEntity ? ((LivingEntity)a).getHealth() : 20;
            float healthB = b instanceof LivingEntity ? ((LivingEntity)b).getHealth() : 20;
            return Float.compare(healthA, healthB);
        });
        
        // Sequência de dano: 3♥, 2♥, 0.5♥, 0.5♥, 0.5♥
        float[] damageSequence = {6.0f, 4.0f, 1.0f, 1.0f, 1.0f};
        
        // Executa em cada alvo
        for (Entity target : targets) {
            Vec3d targetPos = target.getPos();
            
            for (int i = 0; i < 5; i++) {
                // Teleporta para perto do alvo
                Vec3d teleportPos = targetPos.add(0, 1, 0);
                player.teleport(teleportPos.x, teleportPos.y, teleportPos.z);
                
                // Aplica dano
                target.damage(world, ModDamage.RELIC, damageSequence[i]);
                
                // Partículas de impacto
                world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    target.getX(), target.getY() + 1, target.getZ(),
                    15, 0.5, 0.5, 0.5, 0.1);
                
                // Pequeno delay entre hits (simulado com agendamento)
                // Na prática, isso acontece tudo rápido
            }
            
            // Volta o player para posição original após cada alvo
            player.teleport(player.getX(), player.getY(), player.getZ());
        }
        
        // Efeito final
        VFX.spawnShadowCurse(world, player.getPos(), 2.0);
    }
}
