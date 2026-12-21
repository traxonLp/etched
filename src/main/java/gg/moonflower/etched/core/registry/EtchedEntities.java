package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.common.entity.MinecartJukebox;
import gg.moonflower.etched.core.Etched;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class EtchedEntities {

    public static final ResourceKey<EntityType<?>> JUKEBOX_MINECART_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Etched.etchedPath("jukebox_minecart"));
    public static final EntityType<MinecartJukebox> JUKEBOX_MINECART = Registry.register(BuiltInRegistries.ENTITY_TYPE, JUKEBOX_MINECART_KEY, EntityType.Builder.<MinecartJukebox>of(MinecartJukebox::new, MobCategory.MISC).noLootTable().sized(0.98F, 0.7F).passengerAttachments(0.1875F).clientTrackingRange(8).build(JUKEBOX_MINECART_KEY));

    public static void init() {
    }
}
