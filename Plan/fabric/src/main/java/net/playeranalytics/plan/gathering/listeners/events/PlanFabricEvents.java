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
package net.playeranalytics.plan.gathering.listeners.events;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.players.NameAndId;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.playeranalytics.plan.PlanFabric;
import net.playeranalytics.plan.gathering.FabricPlayerPositionTracker;

import java.net.SocketAddress;
import java.util.Collection;
import java.util.UUID;

public class PlanFabricEvents {

    public static final Event<OnKilled> ON_KILLED = EventFactory.createArrayBacked(OnKilled.class, callbacks -> (killed, killer, damageSource) -> {
        for (OnKilled callback : callbacks) {
            callback.onKilled(killed, killer, damageSource);
        }
    });

    public static final Event<OnCommand> ON_COMMAND = EventFactory.createArrayBacked(OnCommand.class, callbacks -> (handler, command) -> {
        for (OnCommand callback : callbacks) {
            callback.onCommand(handler, command);
        }
    });

    public static final Event<OnMove> ON_MOVE = EventFactory.createArrayBacked(OnMove.class, callbacks -> (handler, packet) -> {
        for (OnMove callback : callbacks) {
            UUID playerUUID = handler.player.getUUID();
            double[] position = FabricPlayerPositionTracker.getPosition(playerUUID);
            double x = position[0];
            double y = position[1];
            double z = position[2];
            float yaw = (float) position[3];
            float pitch = (float) position[4];
            if (FabricPlayerPositionTracker.moved(playerUUID, packet.getX(x), packet.getY(y), packet.getZ(z), packet.getYRot(yaw), packet.getXRot(pitch))) {
                callback.onMove(handler, packet);
            }
        }
    });

    public static final Event<OnGameModeChange> ON_GAMEMODE_CHANGE = EventFactory.createArrayBacked(OnGameModeChange.class, callbacks -> (handler, packet) -> {
        for (OnGameModeChange callback : callbacks) {
            callback.onGameModeChange(handler, packet);
        }
    });

    public static final Event<OnPlayerKicked> ON_KICKED = EventFactory.createArrayBacked(OnPlayerKicked.class, callbacks -> (source, targets, reason) -> {
        for (OnPlayerKicked callback : callbacks) {
            callback.onKicked(source, targets, reason);
        }
    });

    public static final Event<OnLogin> ON_LOGIN = EventFactory.createArrayBacked(OnLogin.class, callbacks -> (address, profile, reason) -> {
        for (OnLogin callback : callbacks) {
            callback.onLogin(address, profile, reason);
        }
    });

    public static final Event<OnClientHandshake> ON_HANDSHAKE = EventFactory.createArrayBacked(OnClientHandshake.class, callbacks -> packet -> {
        for (OnClientHandshake callback : callbacks) {
            callback.onHandshake(packet);
        }
    });

    public static final Event<OnBlockInteract> ON_BLOCK_INTERACT = EventFactory.createArrayBacked(OnBlockInteract.class, callbacks -> (player, level, hitResult) -> {
        for (OnBlockInteract callback : callbacks) {
            callback.onInteract(player, level, hitResult);
        }
    });

    public static final Event<OnBlockPlace> ON_BLOCK_PLACE = EventFactory.createArrayBacked(OnBlockPlace.class, callbacks -> (player, level, pos, state) -> {
        for (OnBlockPlace callback : callbacks) {
            callback.onBlockPlace(player, level, pos, state);
        }
    });

    public static final Event<OnBlockBreak> ON_BLOCK_BREAK = EventFactory.createArrayBacked(OnBlockBreak.class, callbacks -> (player, level, pos, state) -> {
        for (OnBlockBreak callback : callbacks) {
            callback.onBlockBreak(player, level, pos, state);
        }
    });

    public static final Event<OnFallingBlockSpawn> ON_FALLING_BLOCK_SPAWN = EventFactory.createArrayBacked(OnFallingBlockSpawn.class, callbacks -> (entity, level, pos, state) -> {
        for (OnFallingBlockSpawn callback : callbacks) {
            callback.onFallingBlockSpawn(entity, level, pos, state);
        }
    });

    public static final Event<OnFallingBlockLand> ON_FALLING_BLOCK_LAND = EventFactory.createArrayBacked(OnFallingBlockLand.class, callbacks -> (entity, level, pos) -> {
        for (OnFallingBlockLand callback : callbacks) {
            callback.onFallingBlockLand(entity, level, pos);
        }
    });

    /**
     * Called when Plan is enabled.
     * <p>
     * This includes, but might not be limited to:
     * <ul>
     * <li>First time the plugin enables successfully</li>
     * <li>Plan is reloaded</li>
     * <li>Plan is enabled after it was disabled</li>
     * </ul>
     * <p>
     * This event provides full access to the Plan instance. However, <strong>it is advised to
     * only call {@link PlanFabric#isSystemEnabled} to determine if the enable was successful.</strong>
     * It is not guaranteed that this event is called when the plugin fails to enable properly.
     */
    public static final Event<OnEnable> ON_ENABLE = EventFactory.createArrayBacked(OnEnable.class, callbacks -> plugin -> {
        for (OnEnable callback : callbacks) {
            callback.onEnable(plugin);
        }
    });

    @FunctionalInterface
    public interface OnKilled {
        /**
         * Called when a living entity is killed
         *
         * @param killed the entity that died
         * @param killer the entity that killed
         */
        void onKilled(LivingEntity killed, Entity killer, DamageSource damageSource);
    }

    @FunctionalInterface
    public interface OnCommand {
        /**
         * Called when a player sends a chat message / command
         *
         * @param handler the handler of the sending player
         * @param message the message sent (starts with "/" if it is a command)
         */
        void onCommand(ServerGamePacketListenerImpl handler, String message);
    }

    @FunctionalInterface
    public interface OnMove {
        /**
         * Called when a sends a valid movement packet
         *
         * @param handler the handler of the sending player
         * @param packet  the send packet
         */
        void onMove(ServerGamePacketListenerImpl handler, ServerboundMovePlayerPacket packet);
    }

    @FunctionalInterface
    public interface OnBlockInteract {
        /**
         * Called when a player interacts with a block
         *
         * @param player    the player interacting
         * @param level     the level where the interaction happens
         * @param hitResult the result of the block interaction
         */
        void onInteract(ServerPlayer player, Level level, BlockHitResult hitResult);
    }

    @FunctionalInterface
    public interface OnBlockPlace {
        /**
         * Called when a player places a block
         *
         * @param player the player placing the block
         * @param level  the level where the block is placed
         * @param pos    the position of the placed block
         * @param state  the state of the placed block
         */
        void onBlockPlace(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state);
    }

    @FunctionalInterface
    public interface OnBlockBreak {
        /**
         * Called when a player breaks a block
         *
         * @param player the player breaking the block
         * @param level  the level where the block is broken
         * @param pos    the position of the broken block
         * @param state  the state of the block before it was broken
         */
        void onBlockBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state);
    }

    @FunctionalInterface
    public interface OnFallingBlockSpawn {
        /**
         * Called when a gravity block turns into a falling block entity
         *
         * @param entity the spawned falling block entity
         * @param level  the level where the entity spawned
         * @param pos    the origin position of the block
         * @param state  the state of the falling block
         */
        void onFallingBlockSpawn(FallingBlockEntity entity, ServerLevel level, BlockPos pos, BlockState state);
    }

    @FunctionalInterface
    public interface OnFallingBlockLand {
        /**
         * Called when a falling block entity lands and turns back into a block
         *
         * @param entity the falling block entity that landed
         * @param level  the level where the block landed
         * @param pos    the landing position of the block
         */
        void onFallingBlockLand(FallingBlockEntity entity, ServerLevel level, BlockPos pos);
    }

    @FunctionalInterface
    public interface OnGameModeChange {
        /**
         * Called when a player changes gamemode
         *
         * @param player      the player that changed gamemodes
         * @param newGameMode the new gamemode
         */
        void onGameModeChange(ServerPlayer player, GameType newGameMode);
    }

    @FunctionalInterface
    public interface OnPlayerKicked {
        /**
         * Called when a player (or multiple) get kicked from the server
         *
         * @param source  the source that initated the kick
         * @param targets the player(s) that got kicked
         * @param reason  the provided kick reason
         */
        void onKicked(CommandSourceStack source, Collection<ServerPlayer> targets, Component reason);
    }

    @FunctionalInterface
    public interface OnLogin {
        /**
         * Called when a player attempts to login
         *
         * @param address the address of the player
         * @param profile the profile of the player
         * @param reason  the provided kick reason (null if player is permitted to join)
         */
        void onLogin(SocketAddress address, NameAndId profile, Component reason);
    }

    @FunctionalInterface
    public interface OnClientHandshake {
        /**
         * Called when a player attempts to login
         *
         * @param packet Handshake packet
         */
        void onHandshake(ClientIntentionPacket packet);
    }

    @FunctionalInterface
    public interface OnEnable {
        void onEnable(PlanFabric plugin);
    }
}
