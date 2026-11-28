package com.muhammaddaffa.nextgens.hooks.itemsadder;

import com.muhammaddaffa.mdlib.task.ExecutorManager;
import com.muhammaddaffa.mdlib.utils.Placeholder;
import com.muhammaddaffa.mdlib.xseries.particles.XParticle;
import com.muhammaddaffa.nextgens.NextGens;
import com.muhammaddaffa.nextgens.api.events.generators.GeneratorBreakEvent;
import com.muhammaddaffa.nextgens.generators.ActiveGenerator;
import com.muhammaddaffa.nextgens.generators.Generator;
import com.muhammaddaffa.nextgens.generators.managers.GeneratorManager;
import com.muhammaddaffa.nextgens.refund.RefundManager;
import com.muhammaddaffa.nextgens.users.UserManager;
import com.muhammaddaffa.nextgens.utils.Utils;
import com.muhammaddaffa.nextgens.utils.VisualAction;
import dev.lone.itemsadder.api.Events.CustomBlockBreakEvent;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Break handling for ItemsAdder custom-block generators.
 *
 * <p>ItemsAdder intercepts the vanilla {@code BlockBreakEvent} for its custom
 * blocks and fires its own {@link CustomBlockBreakEvent} instead, so the
 * vanilla break path in {@code GeneratorBreakListener} never sees these
 * breaks (it also ignores cancelled events). This listener is the
 * ItemsAdder equivalent of that path, and is only registered when ItemsAdder
 * is installed (see {@code NextGens.hooks()}).</p>
 *
 * <p>The ItemsAdder event is cancelled and the pickup is performed by
 * NextGens itself, so ItemsAdder does not also drop its own block loot and
 * the generator is not duplicated.</p>
 */
public record ItemsAdderBreakListener(
        GeneratorManager generatorManager,
        UserManager userManager,
        RefundManager refundManager
) implements Listener {

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    private void onCustomBlockBreak(CustomBlockBreakEvent event) {
        Block block = event.getBlock();
        ActiveGenerator active = this.generatorManager.getActiveGenerator(block);
        if (active == null) {
            return;
        }
        Generator generator = active.getGenerator();
        if (generator == null || !generator.hasCustomBlock()) {
            return;
        }
        if (!generator.customBlock().equalsIgnoreCase(event.getNamespacedID())) {
            return;
        }

        Player player = event.getPlayer();
        FileConfiguration config = NextGens.DEFAULT_CONFIG.getConfig();

        if (!isPlayerAllowedToBreak(active, player)) {
            event.setCancelled(true);
            NextGens.DEFAULT_CONFIG.sendMessage(player, "messages.not-owner");
            Utils.bassSound(player);
            return;
        }

        if (active.isCorrupted()) {
            event.setCancelled(true);
            NextGens.DEFAULT_CONFIG.sendMessage(player, "messages.pickup-broken");
            Utils.bassSound(player);
            return;
        }

        GeneratorBreakEvent breakEvent = new GeneratorBreakEvent(generator, player);
        Bukkit.getPluginManager().callEvent(breakEvent);
        if (breakEvent.isCancelled()) {
            event.setCancelled(true);
            return;
        }

        // Cancel ItemsAdder's own break handling (its loot drop) and pick
        // the generator up the same way the vanilla break path does.
        event.setCancelled(true);
        synchronized (this.generatorManager) {
            if (active.getGenerator() != generator || active.isCorrupted()
                    || !isPlayerAllowedToBreak(active, player)
                    || !this.generatorManager.unregisterGenerator(active)) {
                return;
            }
            GeneratorManager.removeGeneratorBlock(block, generator);
        }

        if (config.getBoolean("drop-on-break")) {
            block.getWorld().dropItemNaturally(block.getLocation(), generator.createItem(1));
        } else {
            this.refundManager.giveGeneratorItems(player, generator, 1);
        }

        Player owner = Bukkit.getPlayer(active.getOwner());
        if (owner != null) {
            VisualAction.send(owner, config, "generator-break-options", new Placeholder()
                    .add("{gen}", active.getGenerator().displayName())
                    .add("{current}", this.generatorManager.getGeneratorCount(owner))
                    .add("{max}", this.userManager.getMaxSlot(owner)));
        }
        if (config.getBoolean("generator-break-options.particles")) {
            ExecutorManager.getProvider().async(() -> block.getWorld().spawnParticle(XParticle.CLOUD.get(), block.getLocation().add(0.5, 0, 0.5), 30, 0.25, 0.25, 0.25, 3));
        }
    }

    private boolean isPlayerAllowedToBreak(ActiveGenerator active, Player player) {
        return active.getOwner().equals(player.getUniqueId()) ||
                this.userManager.getUser(active.getOwner()).isMember(player.getUniqueId()) ||
                player.hasPermission("nextgens.break.others");
    }
}
