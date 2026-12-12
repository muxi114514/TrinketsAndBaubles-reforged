package xzeroair.trinkets.events;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import xzeroair.trinkets.capabilities.magic.MagicStats;
import xzeroair.trinkets.capabilities.race.EntityProperties;
import xzeroair.trinkets.network.NetworkHandler;
import xzeroair.trinkets.network.PlayerDataSync;
import xzeroair.trinkets.network.SyncRaceDataPacket;

public class CapabilityEventHandler {

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        final EntityProperties properties = EntityProperties.get(event.player);
        final MagicStats magic = MagicStats.get(event.player);
        if (event.phase == TickEvent.Phase.START) {
            if (properties != null) {
                properties.onUpdatePre();
            }
            return;
        }
        if (properties != null) {
            properties.onUpdate();
        }
        if (magic != null) {
            magic.onUpdate();
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        final EntityProperties properties = EntityProperties.get(living);
        if (properties != null) {
            properties.onJoinWorld();
        }
        final MagicStats magic = MagicStats.get(living);
        if (magic != null) {
            magic.onJoinWorld();
        }
    }

    /**
     * A tracking client has a fresh entity, even when the server's race has not changed.
     */
    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer observer) || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        final EntityProperties properties = EntityProperties.get(target);
        if (properties != null) {
            NetworkHandler.sendTo(new SyncRaceDataPacket(target, properties.saveToNBT(new CompoundTag())), observer);
        }
    }

    /**
     * 0.34.1: after a dimension change the client has a new player, so resend the race data and mana
     */
    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        final EntityProperties properties = EntityProperties.get(player);
        if (properties != null) {
            properties.onChangedDimension(event.getFrom(), event.getTo());
            PlayerDataSync.sync(player);
        }
        final MagicStats magic = MagicStats.get(player);
        if (magic != null) {
            magic.onChangedDimension(event.getFrom(), event.getTo());
        }
    }

    /**
     * 0.34.1: refresh the player's size for their race and send their data on login
     */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            final EntityProperties properties = EntityProperties.get(player);
            if (properties != null) {
                player.refreshDimensions();
            }
            PlayerDataSync.sync(player);
        }
    }

    /**
     * 0.34.1: send the player's data again after respawning
     */
    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerDataSync.sync(player);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        final Player original = event.getOriginal();
        final Player clone = event.getEntity();
        final boolean keepInventory = clone.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        original.reviveCaps();
        try {
            final EntityProperties oldProperties = EntityProperties.get(original);
            final EntityProperties newProperties = EntityProperties.get(clone);
            if (oldProperties != null && newProperties != null) {
                newProperties.copyFrom(oldProperties, event.isWasDeath(), keepInventory);
            }
            final MagicStats oldMagic = MagicStats.get(original);
            final MagicStats newMagic = MagicStats.get(clone);
            if (oldMagic != null && newMagic != null) {
                newMagic.copyFrom(oldMagic, event.isWasDeath(), keepInventory);
            }
        } finally {
            original.invalidateCaps();
        }
    }
}
