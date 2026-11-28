package com.muhammaddaffa.nextgens.hooks.itemsadder;

import com.muhammaddaffa.mdlib.task.ExecutorManager;
import com.muhammaddaffa.mdlib.utils.Logger;
import com.muhammaddaffa.nextgens.generators.managers.GeneratorManager;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Reloads generator definitions once ItemsAdder has finished loading its
 * data. ItemsAdder loads asynchronously, so at NextGens startup (and on
 * {@code /ia reload}) a {@code custom-block} generator may have been skipped
 * because its block was not in the registry yet; this event is the signal
 * that the registry is ready and the skipped definitions can load.
 *
 * <p>Only registered when ItemsAdder is installed (see {@code NextGens.hooks()}).</p>
 */
public record ItemsAdderLoadListener(
        GeneratorManager generatorManager
) implements Listener {

    @EventHandler
    private void onItemsAdderLoad(ItemsAdderLoadDataEvent event) {
        Logger.info("ItemsAdder finished loading data; reloading generators...");
        this.generatorManager.loadGenerators();
        ExecutorManager.getProvider().async(this.generatorManager::refreshActiveGenerator);
    }
}
