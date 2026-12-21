package gg.moonflower.etched.common.item;

import gg.moonflower.etched.core.registry.EtchedEntities;
import net.minecraft.core.dispenser.MinecartDispenseItemBehavior;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.block.DispenserBlock;

/**
 * @author Ocelot
 */
public class MinecartJukeboxItem extends MinecartItem {

    public MinecartJukeboxItem(Item.Properties properties) {
        super(EtchedEntities.JUKEBOX_MINECART, properties);
        DispenserBlock.registerBehavior(this, new MinecartDispenseItemBehavior(EtchedEntities.JUKEBOX_MINECART));
    }
}
