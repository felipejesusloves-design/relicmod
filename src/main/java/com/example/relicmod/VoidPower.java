package com.example.relicmod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossPart;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

import java.util.*;

public class VoidPower extends RelicItem {
    
    // Sistema de corações azuis (absorção)
    private static final Map<UUID, Float> ABSORPTION_HEARTS = new HashMap<>();
    private static final Set<UUID> KILLED_MOBS = new HashSet<>(); // Para evitar duplicação
    
    // Cooldown interno para dano da passiva
    private static final Map<UUID, Long> LAST_DRAIN_TIME = new HashMap<>();
    private static final long DRAIN_COOLDOWN = 2000; // 2 segundos entre drains
    
    public VoidPower(Settings settings) {
        super(settings, 100, 250); // 5s standard, 12.5s ultimate
    }
    
    @Override
    public void applyPassive(ServerPlayerEntity player, int energy) {
        UUID playerId = player.getUuid();
        
        // Aplica absorção se tiver corações azuis
        if (ABSORPTION_HEARTS.containsKey(playerId)) {
            float hearts = ABSORPTION_HEARTS.get(playerId);
            if (hearts > 0) {
                // Converte corações em pontos de vida de absorção (1 coração = 2 HP)
                int absorptionHP = (int)(hearts * 2);
                
                // Remove efeito antigo se existir
                player.removeStatusEffect(StatusEffects.ABSORPTION);
                
                // Adiciona novo efeito de absorção
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, absorptionHP - 1));
            }
        }
        
        // Drain contínuo de mobs próximos (opcional - pode remover se quiser só na morte)
        drainNearbyMobs(player);
    }
    
    @Override
    protected boolean useStandard(ServerPlayerEntity player, ServerWorld world, int energy) {
        UUID playerId = player.getUuid();
        
        // Rouba 20% da vida vermelha de entidades em raio de 5 blocos
        double range = 5.0;
        float totalStolen = 0;
        int playersHit = 0;
        int mobsHit = 0;
        int bossesHit = 0;
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            if (!(entity instanceof LivingEntity)) continue;
            
            double dist = entity.squaredDistanceTo(player);
            if (dist > range * range) continue;
            
            LivingEntity living = (LivingEntity) entity;
            float maxHealth = living.getMaxHealth();
            float currentHealth = living.getHealth();
            
            if (currentHealth <= 0) continue;
            
            // Calcula 20% da vida atual
            float stealAmount = currentHealth * 0.2f;
            
            // Aplica dano à entidade
            entity.damage(world, ModDamage.RELIC, stealAmount);
            
            // Determina tipo de entidade para conversão em corações azuis
            if (entity instanceof PlayerEntity) {
                playersHit++;
                totalStolen += stealAmount;
            } else if (isBoss(entity)) {
                bossesHit++;
                totalStolen += stealAmount;
            } else {
                mobsHit++;
                totalStolen += stealAmount;
            }
            
            // Partículas de drain
            world.spawnParticles(ParticleTypes.SOUL,
                entity.getX(), entity.getY() + 1, entity.getZ(),
                8, 0.3, 0.3, 0.3, 0.05);
        }
        
        // Converte vida roubada em corações azuis
        if (totalStolen > 0) {
            float heartsGained = 0;
            
            // Players: 1 coração azul por player
            heartsGained += playersHit * 1.0f;
            
            // Mobs: 0.5 coração azul por mob
            heartsGained += mobsHit * 0.5f;
            
            // Bosses: 10 corações azuis por boss
            heartsGained += bossesHit * 10.0f;
            
            addAbsorptionHearts(playerId, heartsGained);
            
            // Feedback visual
            world.spawnParticles(ParticleTypes.DRAGON_BREATH,
                player.getX(), player.getY() + 1, player.getZ(),
                20, 0.5, 0.5, 0.5, 0.1);
        }
        
        return true;
    }
    
    @Override
    public boolean hasUltimate() {
        return true;
    }
    
    @Override
    protected boolean useUltimate(ServerPlayerEntity player, ServerWorld world, int energy) {
        Vec3d center = player.getPos();
        double radius = 15.0;
        
        // Fase 1: Sugar todas as entidades para o centro
        List<Entity> affectedEntities = new ArrayList<>();
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            
            double dist = entity.squaredDistanceTo(center);
            if (dist <= radius * radius) {
                affectedEntities.add(entity);
            }
        }
        
        if (affectedEntities.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal("Nenhuma entidade na área!"), true);
            return false;
        }
        
        // Animação de sugar (múltiplos ticks)
        suckEntities(world, affectedEntities, center, radius);
        
        // Fase 2: Explosão após sugar
        world.createExplosion(null, center.x, center.y, center.z, 
            4.0f, false, World.ExplosionSourceType.MOB);
        
        // Partículas de explosão do vazio
        for (int i = 0; i < 50; i++) {
            double angle = Math.random() * Math.PI * 2;
            double speed = Math.random() * 2;
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            
            world.spawnParticles(ParticleTypes.PORTAL,
                center.x, center.y + 1, center.z,
                1, vx, 0.5, vz, 0.1);
        }
        
        return true;
    }
    
    // ---------- Sistema de Absorção ----------
    
    /** Chamado quando um mob morre (precisa ser chamado externamente) */
    public static void onMobKilled(ServerPlayerEntity player, Entity killedEntity) {
        UUID playerId = player.getUuid();
        UUID mobId = killedEntity.getUuid();
        
        // Evita duplicação (único por mob)
        if (KILLED_MOBS.contains(mobId)) return;
        KILLED_MOBS.add(mobId);
        
        // Limpa mobs antigos do set (mantém apenas últimos 100)
        if (KILLED_MOBS.size() > 100) {
            Iterator<UUID> it = KILLED_MOBS.iterator();
            for (int i = 0; i < 50 && it.hasNext(); i++) {
                it.next();
                it.remove();
            }
        }
        
        float maxHealth = killedEntity instanceof LivingEntity ? 
            ((LivingEntity)killedEntity).getMaxHealth() : 20;
        
        float heartsGained = calculateHeartsFromHealth(maxHealth, killedEntity);
        
        if (heartsGained > 0) {
            addAbsorptionHearts(playerId, heartsGained);
            
            // Partículas de ganho
            ServerWorld world = (ServerWorld) player.getWorld();
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                player.getX(), player.getY() + 1, player.getZ(),
                10, 0.3, 0.3, 0.3, 0.05);
        }
    }
    
    private static float calculateHeartsFromHealth(float maxHealth, Entity entity) {
        // Boss: 10 corações
        if (isBoss(entity)) {
            return 10.0f;
        }
        
        // Player: 5 corações
        if (entity instanceof PlayerEntity) {
            return 5.0f;
        }
        
        // Mobs: escala com vida (arredondando pra baixo)
        // < 20: 0 corações
        // 20-29: 1 coração
        // 30-39: 2 corações
        // etc.
        if (maxHealth < 20) return 0;
        
        int hearts = (int)((maxHealth - 10) / 10);
        return Math.min(hearts, 5); // Máximo 5 corações
    }
    
    private static void addAbsorptionHearts(UUID playerId, float hearts) {
        float current = ABSORPTION_HEARTS.getOrDefault(playerId, 0f);
        float newValue = Math.min(current + hearts, 20); // Máximo 20 corações
        
        ABSORPTION_HEARTS.put(playerId, newValue);
    }
    
    /** Limpa corações azuis (chamar quando necessário) */
    public static void clearAbsorption(UUID playerId) {
        ABSORPTION_HEARTS.remove(playerId);
    }
    
    // ---------- Helpers ----------
    
    private static boolean isBoss(Entity entity) {
        if (entity instanceof BossPart) return true;
        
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
        
        ServerWorld world = (ServerWorld) player.getWorld();
        double range = 3.0;
        
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            if (!(entity instanceof LivingEntity)) continue;
            
            double dist = entity.squaredDistanceTo(player);
            if (dist > range * range) continue;
            
            // Drena 0.5 corações por segundo
            entity.damage(world, ModDamage.RELIC, 1.0f);
            
            // Partículas de drain
            world.spawnParticles(ParticleTypes.SOUL,
                entity.getX(), entity.getY() + 1, entity.getZ(),
                3, 0.2, 0.2, 0.2, 0.03);
        }
    }
    
    private void suckEntities(ServerWorld world, List<Entity> entities, Vec3d center, double radius) {
        // Simula sucção em múltiplos passos
        for (int step = 0; step < 20; step++) {
            for (Entity entity : entities) {
                if (!entity.isAlive()) continue;
                
                Vec3d pos = entity.getPos();
                Vec3d direction = center.subtract(pos).normalize();
                
                // Move entidade em direção ao centro
                double pullStrength = 0.5 * (1.0 - (pos.distanceTo(center) / radius));
                Vec3d newPos = pos.add(direction.multiply(pullStrength));
                
                entity.teleport(newPos.x, newPos.y, newPos.z);
                
                // Partículas de sucção
                world.spawnParticles(ParticleTypes.PORTAL,
                    entity.getX(), entity.getY() + 1, entity.getZ(),
                    2, 0.1, 0.1, 0.1, 0.05);
            }
            
            // Pequena pausa entre steps (na prática acontece tudo rápido)
        }
    }
}
