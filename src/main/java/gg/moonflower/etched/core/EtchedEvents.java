package gg.moonflower.etched.core;

import gg.moonflower.etched.common.component.AlbumCoverComponent;
import gg.moonflower.etched.core.registry.EtchedBlocks;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class EtchedEvents {

    public static void init() {
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((originalEntity, newEntity, origin, destination) -> {
            if (newEntity instanceof ItemEntity entity && destination.dimension() == Level.NETHER) {
                ItemStack oldStack = entity.getItem();
                if (oldStack.getItem() != EtchedBlocks.RADIO.asItem()) {
                    return;
                }

                ItemStack newStack = new ItemStack(EtchedBlocks.PORTAL_RADIO_ITEM, oldStack.getCount());
                newStack.applyComponents(oldStack.getComponentsPatch());
                entity.setItem(newStack);
            }
        });
    }

    /**
     * Called by the grindstone to compute a custom result for album covers.
     *
     * @param top    The top input item
     * @param bottom The bottom input item
     * @return The result to use or <code>null</code> to use the vanilla result
     */
    public static @Nullable ItemStack getGrindstoneResult(ItemStack top, ItemStack bottom) {
        if (top.isEmpty() == bottom.isEmpty()) {
            return null;
        }

        ItemStack stack = top.isEmpty() ? bottom : top;
        AlbumCoverComponent albumCover = stack.get(EtchedComponents.ALBUM_COVER);
        if (albumCover != null && !albumCover.getCoverStack().isEmpty()) {
            ItemStack result = stack.copyWithCount(1);
            result.set(EtchedComponents.ALBUM_COVER, albumCover.toBuilder().setCoverStack(ItemStack.EMPTY).build());
            return result;
        }
        return null;
    }
}
