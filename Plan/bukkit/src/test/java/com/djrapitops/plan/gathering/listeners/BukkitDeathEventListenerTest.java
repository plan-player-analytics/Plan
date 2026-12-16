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
package com.djrapitops.plan.gathering.listeners;

import com.djrapitops.plan.gathering.cache.ExplosionCache;
import com.djrapitops.plan.gathering.cache.FallingBlockCache;
import com.djrapitops.plan.gathering.listeners.bukkit.DeathEventListener;
import com.djrapitops.plan.identification.ServerInfo;
import com.djrapitops.plan.processing.Processing;
import com.djrapitops.plan.utilities.logging.ErrorLogger;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * Test for {@link DeathEventListener}
 */
class BukkitDeathEventListenerTest {

    private static final IllegalStateException WRONG_THREAD = new IllegalStateException("Thread failed main thread check");

    @Test
    void shooterIsFoundWhenProjectileIsInCurrentRegion() {
        Player shooter = mock(Player.class);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(shooter);

        assertEquals(Optional.of(shooter), createListener(true).findKiller(mockDamagedBy(arrow)));
    }

    @Test
    void shooterIsNotLookedUpWhenProjectileIsInAnotherRegion() {
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenThrow(WRONG_THREAD);

        assertEquals(Optional.empty(), createListener(false).findKiller(mockDamagedBy(arrow)));
    }

    @Test
    void ownerIsNotLookedUpWhenPetIsInAnotherRegion() {
        Wolf wolf = mock(Wolf.class);
        when(wolf.isTamed()).thenThrow(WRONG_THREAD);

        assertEquals(Optional.empty(), createListener(false).findKiller(mockDamagedBy(wolf)));
    }

    @Test
    void sourceIsNotLookedUpWhenTntIsInAnotherRegion() {
        TNTPrimed tnt = mock(TNTPrimed.class);
        when(tnt.getSource()).thenThrow(WRONG_THREAD);

        assertEquals(Optional.empty(), createListener(false).findKiller(mockDamagedBy(tnt)));
    }

    @Test
    void playerInAnotherRegionIsStillTheKiller() {
        Player killer = mock(Player.class);

        assertEquals(Optional.of(killer), createListener(false).findKiller(mockDamagedBy(killer)));
    }

    @Test
    void weaponIsUnknownWhenPlayerIsInAnotherRegion() {
        Player killer = mock(Player.class);
        when(killer.getInventory()).thenThrow(WRONG_THREAD);

        assertEquals("Unknown", createListener(false).findWeapon(mockDamagedBy(killer)));
    }

    @Test
    void weaponIsFoundWhenPlayerIsInCurrentRegion() {
        Player killer = mock(Player.class);
        PlayerInventory inventory = mock(PlayerInventory.class);
        ItemStack item = mock(ItemStack.class);
        when(killer.getInventory()).thenReturn(inventory);
        when(inventory.getItemInMainHand()).thenReturn(item);
        when(item.getType()).thenReturn(Material.DIAMOND_SWORD);

        assertEquals("Diamond Sword", createListener(true).findWeapon(mockDamagedBy(killer)));
    }

    private Entity mockDamagedBy(Entity damager) {
        EntityDamageByEntityEvent damageEvent = mock(EntityDamageByEntityEvent.class);
        when(damageEvent.getDamager()).thenReturn(damager);
        Entity dead = mock(Player.class);
        when(dead.getLastDamageCause()).thenReturn(damageEvent);
        return dead;
    }

    private DeathEventListener createListener(boolean ownedByCurrentRegion) {
        return new DeathEventListener(
                mock(ServerInfo.class), mock(Processing.class), mock(ErrorLogger.class),
                mock(ExplosionCache.class), mock(FallingBlockCache.class)
        ) {
            @Override
            protected boolean isOwnedByCurrentRegion(Entity entity) {
                return ownedByCurrentRegion;
            }
        };
    }
}
