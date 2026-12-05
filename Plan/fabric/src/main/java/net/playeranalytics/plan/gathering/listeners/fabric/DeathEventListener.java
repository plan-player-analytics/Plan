/*
 *  This file is part of Player Analytics (Plan).
 *
 *  Plan is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License v3 as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  Plan is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License
 *  along with Plan. If not, see <https://www.gnu.org/licenses/>.
 */
package net.playeranalytics.plan.gathering.listeners.fabric;

import com.djrapitops.plan.delivery.formatting.EntityNameFormatter;
import com.djrapitops.plan.delivery.formatting.ItemNameFormatter;
import com.djrapitops.plan.gathering.cache.*;
import com.djrapitops.plan.gathering.domain.ActiveSession;
import com.djrapitops.plan.gathering.domain.DeathCause;
import com.djrapitops.plan.gathering.domain.PlayerKill;
import com.djrapitops.plan.identification.ServerInfo;
import com.djrapitops.plan.processing.Processing;
import com.djrapitops.plan.processing.processors.player.MobKillProcessor;
import com.djrapitops.plan.processing.processors.player.PlayerKillProcessor;
import com.djrapitops.plan.utilities.logging.ErrorContext;
import com.djrapitops.plan.utilities.logging.ErrorLogger;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.playeranalytics.plan.gathering.listeners.FabricListener;
import net.playeranalytics.plan.gathering.listeners.events.PlanFabricEvents;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Singleton
public class DeathEventListener implements FabricListener {

    private final Processing processing;
    private final ErrorLogger errorLogger;
    private final ServerInfo serverInfo;
    private final ExplosionCache explosionCache;
    private final FallingBlockCache fallingBlockCache;

    private boolean isEnabled = false;
    private boolean wasRegistered = false;

    @Inject
    public DeathEventListener(
            ServerInfo serverInfo,
            Processing processing,
            ErrorLogger errorLogger,
            ExplosionCache explosionCache,
            FallingBlockCache fallingBlockCache
    ) {
        this.serverInfo = serverInfo;
        this.processing = processing;
        this.errorLogger = errorLogger;
        this.explosionCache = explosionCache;
        this.fallingBlockCache = fallingBlockCache;
    }

    @Override
    public void register() {
        if (this.wasRegistered) {
            return;
        }
        registerFallingBlockListeners();

        PlanFabricEvents.ON_BLOCK_INTERACT.register((player, level, hitResult) -> {
            if (!this.isEnabled) return;

            Block block = level.getBlockState(hitResult.getBlockPos()).getBlock();
            if (block instanceof BedBlock || block instanceof RespawnAnchorBlock) {
                explosionCache.store(new ExplosionMetadata(
                        getBlockName(block),
                        player.getUUID(),
                        level.dimension().toString(),
                        hitResult.getBlockPos().getX(),
                        hitResult.getBlockPos().getY(),
                        hitResult.getBlockPos().getZ(),
                        System.currentTimeMillis()
                ));
            }
        });

        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, killer, killedEntity, damageSource) ->
                {
                    if (!this.isEnabled) {
                        return;
                    }
                    if (killedEntity instanceof ServerPlayer
                            && damageSource.is(DamageTypes.IN_WALL)
                            && getSuffocationBlock(killedEntity).isPresent()) {
                        return;
                    }
                    Entity directCause = Objects.requireNonNullElse(damageSource.getDirectEntity(), killer);
                    PlanFabricEvents.ON_KILLED.invoker().onKilled(killedEntity, directCause, damageSource);
                }
        );

        PlanFabricEvents.ON_KILLED.register((victim, directCause, damageSource) -> {
            if (!this.isEnabled) {
                return;
            }
            long time = System.currentTimeMillis();
            if (victim instanceof ServerPlayer) {
                // Process Death
                SessionCache.getCachedSession(victim.getUUID()).ifPresent(ActiveSession::addDeath);
            }

            try {
                Optional<ServerPlayer> foundKiller = getCause(directCause, victim, damageSource);
                if (foundKiller.isEmpty()) {
                    return;
                }

                ServerPlayer player = foundKiller.get();

                Runnable processor = victim instanceof ServerPlayer
                        ? new PlayerKillProcessor(getKiller(player), getVictim((ServerPlayer) victim), serverInfo.getServerIdentifier(), findWeapon(directCause, victim, damageSource), findDeathCause(directCause, damageSource), time)
                        : new MobKillProcessor(player.getUUID());
                processing.submitCritical(processor);
            } catch (Exception | NoSuchMethodError e) {
                errorLogger.error(e, ErrorContext.builder().related(getClass(), victim, directCause).build());
            }
        });

        this.enable();
        this.wasRegistered = true;
    }

    private Optional<ExplosionMetadata> getRecentBlockExplosion(LivingEntity victim) {
        return explosionCache.getRecentExplosion(
                victim.level().dimension().toString(),
                victim.getX(),
                victim.getY(),
                victim.getZ(),
                System.currentTimeMillis()
        );
    }

    private void registerFallingBlockListeners() {
        PlanFabricEvents.ON_BLOCK_PLACE.register((player, level, pos, state) -> {
            if (!this.isEnabled) return;
            String blockName = getBlockName(state.getBlock());
            if (isGravityBlockType(blockName)) {
                fallingBlockCache.recordTrigger(
                        level.dimension().toString(),
                        pos.getX(), pos.getY(), pos.getZ(),
                        player.getUUID()
                );
            }
        });

        PlanFabricEvents.ON_BLOCK_BREAK.register((player, level, pos, state) -> {
            if (!this.isEnabled) return;
            boolean isGravity = isGravityBlockType(getBlockName(state.getBlock()));
            boolean hasGravityAbove = isGravityBlockType(getBlockName(level.getBlockState(pos.above()).getBlock()));
            if (!isGravity && !hasGravityAbove) return;

            String worldId = level.dimension().toString();
            if (isGravity) {
                fallingBlockCache.invalidateLandedBlock(worldId, pos.getX(), pos.getY(), pos.getZ());
            }
            if (hasGravityAbove) {
                fallingBlockCache.recordTrigger(worldId, pos.getX(), pos.getY(), pos.getZ(), player.getUUID());
            }
        });

        PlanFabricEvents.ON_FALLING_BLOCK_SPAWN.register((entity, level, pos, state) -> {
            if (!this.isEnabled) return;
            String blockName = getBlockName(state.getBlock());
            if (isGravityBlockType(blockName)) {
                fallingBlockCache.trackFallingBlock(
                        entity.getUUID(), level.dimension().toString(),
                        pos.getX(), pos.getY(), pos.getZ(), blockName
                );
            }
        });

        PlanFabricEvents.ON_FALLING_BLOCK_LAND.register((entity, level, pos) -> {
            if (!this.isEnabled) return;
            fallingBlockCache.markBlockLanded(
                    entity.getUUID(), level.dimension().toString(),
                    pos.getX(), pos.getY(), pos.getZ()
            );
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
            if (!this.isEnabled) return;
            if (source.is(DamageTypes.IN_WALL)) {
                getSuffocationBlock(entity);
            }
        });
    }

    private String getBlockName(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath().toUpperCase(Locale.ROOT);
    }

    private boolean isGravityBlockType(String typeName) {
        return "SAND".equals(typeName)
                || "RED_SAND".equals(typeName)
                || "GRAVEL".equals(typeName)
                || typeName.endsWith("_CONCRETE_POWDER");
    }

    private Optional<FallingBlockMetadata> getSuffocationBlock(LivingEntity victim) {
        BlockPos eyePos = BlockPos.containing(victim.getX(), victim.getEyeY(), victim.getZ());
        return fallingBlockCache.getLandedBlock(
                victim.level().dimension().toString(),
                eyePos.getX(), eyePos.getY(), eyePos.getZ()
        );
    }

    private Optional<ServerPlayer> getBlockExplosionKiller(LivingEntity victim, DamageSource damageSource) {
        if (damageSource != null && damageSource.is(DamageTypes.BAD_RESPAWN_POINT) && victim.level() instanceof ServerLevel serverLevel) {
            return getRecentBlockExplosion(victim)
                    .map(ExplosionMetadata::playerUUID)
                    .map(serverLevel.getServer().getPlayerList()::getPlayer);
        }
        return Optional.empty();
    }

    private Optional<ServerPlayer> getSuffocationKiller(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel serverLevel)) return Optional.empty();
        return getSuffocationBlock(victim)
                .map(FallingBlockMetadata::playerUUID)
                .map(serverLevel.getServer().getPlayerList()::getPlayer);
    }

    private String getBlockExplosionWeapon(LivingEntity victim) {
        return getRecentBlockExplosion(victim)
                .map(ExplosionMetadata::explosionBlockName)
                .map(new ItemNameFormatter()::apply)
                .orElse("Block Explosion");
    }

    private String getSuffocationWeapon(LivingEntity victim) {
        return getSuffocationBlock(victim)
                .map(meta -> new ItemNameFormatter().apply(meta.blockName()))
                .orElse("Suffocation");
    }

    private PlayerKill.Killer getKiller(ServerPlayer killer) {
        return new PlayerKill.Killer(killer.getUUID(), killer.getName().getString());
    }

    private PlayerKill.Victim getVictim(ServerPlayer victim) {
        return new PlayerKill.Victim(victim.getUUID(), victim.getName().getString());
    }

    public Optional<ServerPlayer> getCause(Entity killer, LivingEntity victim, DamageSource damageSource) {
        if (killer instanceof ServerPlayer player) return Optional.of(player);
        if (killer instanceof TamableAnimal tamed) return getOwner(tamed);
        if (killer instanceof Projectile projectile) return getShooter(projectile);
        if (killer instanceof PrimedTnt tnt) {
            Entity source = tnt.getOwner();
            if (source instanceof ServerPlayer player) return Optional.of(player);
        }
        if (killer == null) {
            if (damageSource != null && damageSource.is(DamageTypes.IN_WALL)) {
                return getSuffocationKiller(victim);
            }
            return getBlockExplosionKiller(victim, damageSource);
        }

        return Optional.empty();
    }

    public DeathCause findDeathCause(Entity killer, DamageSource damageSource) {
        if (damageSource != null) {
            if (damageSource.is(DamageTypes.BAD_RESPAWN_POINT)
                    || damageSource.is(DamageTypes.EXPLOSION)
                    || damageSource.is(DamageTypes.PLAYER_EXPLOSION)) {
                return DeathCause.EXPLOSION;
            }
            if (damageSource.is(DamageTypes.IN_WALL)) {
                return DeathCause.SUFFOCATION;
            }
            if (damageSource.is(DamageTypes.THORNS)) {
                return DeathCause.OTHER;
            }
        }

        if (killer == null) return DeathCause.OTHER;
        if (killer instanceof ServerPlayer) return DeathCause.MELEE;
        if (killer instanceof TamableAnimal) return DeathCause.PET;
        if (killer instanceof Projectile) return DeathCause.PROJECTILE;
        if (killer instanceof PrimedTnt) return DeathCause.EXPLOSION;

        return DeathCause.OTHER;
    }

    public String findWeapon(Entity killer, LivingEntity victim, DamageSource damageSource) {
        if (killer == null) {
            if (damageSource != null && damageSource.is(DamageTypes.IN_WALL)) {
                return getSuffocationWeapon(victim);
            }
            return getBlockExplosionWeapon(victim);
        }
        if (killer instanceof ServerPlayer player) return getItemInHand(player);
        if (killer instanceof PrimedTnt) return "TNT";

        // Projectile, EnderCrystal and all other causes that are not known yet
        return new EntityNameFormatter().apply(killer.getType().getDescription().getString());
    }

    private String getItemInHand(ServerPlayer killer) {
        ItemStack itemInHand = killer.getMainHandItem();
        return itemInHand.getItemName().getString();
    }

    private Optional<ServerPlayer> getShooter(Projectile projectile) {
        Entity source = projectile.getOwner();
        if (source instanceof ServerPlayer player) {
            return Optional.of(player);
        }

        return Optional.empty();
    }

    private Optional<ServerPlayer> getOwner(TamableAnimal tameable) {
        if (!tameable.isTame()) {
            return Optional.empty();
        }

        Entity owner = tameable.getOwner();
        if (owner instanceof ServerPlayer player) {
            return Optional.of(player);
        }

        return Optional.empty();
    }

    @Override
    public boolean isEnabled() {
        return this.isEnabled;
    }

    @Override
    public void enable() {
        this.isEnabled = true;
    }

    @Override
    public void disable() {
        this.isEnabled = false;
    }
}