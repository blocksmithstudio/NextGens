package com.muhammaddaffa.nextgens.hooks.itemsadder;

import com.muhammaddaffa.mdlib.utils.Logger;
import dev.lone.itemsadder.api.CustomBlock;
import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Guarded ItemsAdder integration.
 *
 * <p>Every public method is safe to call when ItemsAdder is not installed:
 * calls are guarded by {@link #isAvailable()} and any {@link NoClassDefFoundError}
 * from a missing ItemsAdder API is caught and logged once. No ItemsAdder type
 * appears in a public signature, so merely loading this class never requires
 * ItemsAdder to be present.</p>
 *
 * <p>Only real ItemsAdder custom <em>blocks</em> are supported, not furniture.
 * The API used here targets ItemsAdder 4 (artifact {@code beer.devs:itemsadder-api}).</p>
 */
public final class ItemsAdderHook {

    private static final AtomicBoolean warned = new AtomicBoolean(false);

    private ItemsAdderHook() {
    }

    /** True when the ItemsAdder plugin is installed and enabled. */
    public static boolean isAvailable() {
        try {
            return Bukkit.getPluginManager().isPluginEnabled("ItemsAdder");
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * True when ItemsAdder has finished loading its data. ItemsAdder loads
     * asynchronously, so a block id may not be in the registry yet even when
     * the plugin is enabled; callers should treat "not loaded yet" as a
     * reason to retry later (see {@link ItemsAdderLoadListener}) instead of
     * as "unknown block".
     */
    public static boolean areItemsLoaded() {
        if (!isAvailable()) {
            return false;
        }
        try {
            return ItemsAdder.areItemsLoaded();
        } catch (NoClassDefFoundError | Exception e) {
            warnOnce("Failed to check whether ItemsAdder finished loading: " + e.getMessage());
            return false;
        }
    }

    /** True when the given namespaced id (for example {@code my_pack:ruby_ore}) is a registered custom block. */
    public static boolean isInRegistry(String namespacedId) {
        if (!isAvailable() || namespacedId == null) {
            return false;
        }
        try {
            return CustomBlock.isInRegistry(namespacedId);
        } catch (NoClassDefFoundError | Exception e) {
            warnOnce("Failed to check the ItemsAdder block registry: " + e.getMessage());
            return false;
        }
    }

    /** The ItemStack for a registered custom block, or null when it does not exist. */
    @Nullable
    public static ItemStack getCustomBlockItem(String namespacedId) {
        if (!isAvailable() || namespacedId == null) {
            return null;
        }
        try {
            CustomStack stack = CustomStack.getInstance(namespacedId);
            if (stack == null) {
                return null;
            }
            return stack.getItemStack();
        } catch (NoClassDefFoundError | Exception e) {
            warnOnce("Failed to get ItemsAdder custom block '" + namespacedId + "': " + e.getMessage());
            return null;
        }
    }

    /**
     * Places a registered custom block at the location. Returns false when the
     * block is not registered or placement failed. Idempotent: callers that
     * only need the correct block present should check
     * {@link #isPlacedCustomBlock(Block, String)} first.
     */
    public static boolean placeCustomBlock(String namespacedId, Location location) {
        if (!isAvailable() || namespacedId == null || location == null || location.getWorld() == null) {
            return false;
        }
        try {
            CustomBlock customBlock = CustomBlock.getInstance(namespacedId);
            if (customBlock == null) {
                return false;
            }
            customBlock.place(location);
            return true;
        } catch (NoClassDefFoundError | Exception e) {
            warnOnce("Failed to place ItemsAdder custom block '" + namespacedId + "': " + e.getMessage());
            return false;
        }
    }

    /** The namespaced id of the custom block already placed at a block, or null when it is not one. */
    @Nullable
    public static String getPlacedCustomBlockId(Block block) {
        if (!isAvailable() || block == null) {
            return null;
        }
        try {
            CustomBlock placed = CustomBlock.byAlreadyPlaced(block);
            return placed == null ? null : placed.getNamespacedID();
        } catch (NoClassDefFoundError | Exception e) {
            warnOnce("Failed to inspect an ItemsAdder custom block: " + e.getMessage());
            return null;
        }
    }

    /** True when the block is the given custom block. */
    public static boolean isPlacedCustomBlock(Block block, String namespacedId) {
        if (namespacedId == null) {
            return false;
        }
        String placedId = getPlacedCustomBlockId(block);
        return placedId != null && placedId.equalsIgnoreCase(namespacedId);
    }

    /**
     * Removes a custom block from the world. Uses the ItemsAdder 4
     * {@code CustomBlock.remove(Location)} API, which also clears the
     * custom-block region entry; setting the block to air alone can leave
     * stale region data behind, which would make the block reappear as a
     * custom block later. Falls back to clearing the region entry by
     * reflection and then setting air when that call reports nothing removed.
     */
    public static void removeCustomBlock(Block block) {
        if (block == null) {
            return;
        }
        if (isAvailable()) {
            try {
                if (CustomBlock.remove(block.getLocation())) {
                    return;
                }
            } catch (NoClassDefFoundError | Exception e) {
                warnOnce("Failed to remove an ItemsAdder custom block: " + e.getMessage());
            }
            removeFromCustomRegion(block.getLocation());
        }
        block.setType(Material.AIR);
    }

    /**
     * {@code CustomBlock.Advanced.removeFromCustomRegion(Location)} exists in
     * ItemsAdder 4 but not in the ItemsAdder 3 API. It is invoked by
     * reflection so this code still compiles and runs against the older API.
     */
    private static void removeFromCustomRegion(Location location) {
        try {
            Class<?> advanced = Class.forName("dev.lone.itemsadder.api.CustomBlock$Advanced");
            Method remove = advanced.getMethod("removeFromCustomRegion", Location.class);
            remove.invoke(null, location);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            // ItemsAdder 3 API: no region cleanup method, setting the block to air is enough.
        } catch (Exception e) {
            warnOnce("Failed to clear ItemsAdder custom block region data: " + e.getMessage());
        }
    }

    private static void warnOnce(String message) {
        if (warned.compareAndSet(false, true)) {
            Logger.warning("[NextGens ItemsAdder] " + message);
        }
    }
}
