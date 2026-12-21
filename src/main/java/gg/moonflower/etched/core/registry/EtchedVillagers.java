package gg.moonflower.etched.core.registry;

import com.google.common.collect.ImmutableSet;
import gg.moonflower.etched.core.Etched;
import gg.moonflower.etched.core.mixin.StructureTemplatePoolAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PoiHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.ProcessorLists;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Registers the bard villager profession and its village houses.
 * <p>
 * The trades of the bard are data driven and can be found in <code>data/etched/trade_set/bard</code>
 * and <code>data/etched/villager_trade/bard</code>.
 */
public class EtchedVillagers {

    public static final ResourceKey<PoiType> BARD_POI_KEY = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, Etched.etchedPath("bard"));
    public static final ResourceKey<VillagerProfession> BARD_KEY = ResourceKey.create(Registries.VILLAGER_PROFESSION, Etched.etchedPath("bard"));

    public static final PoiType BARD_POI = PoiHelper.register(BARD_POI_KEY.identifier(), 1, 1, Blocks.NOTE_BLOCK);
    public static final VillagerProfession BARD = Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, BARD_KEY, new VillagerProfession(
            Component.translatable("entity.minecraft.villager.etched.bard"),
            poi -> poi.is(BARD_POI_KEY),
            poi -> poi.is(BARD_POI_KEY),
            ImmutableSet.of(),
            ImmutableSet.of(),
            null,
            Int2ObjectMap.ofEntries(
                    Int2ObjectMap.entry(1, tradeSet(1)),
                    Int2ObjectMap.entry(2, tradeSet(2)),
                    Int2ObjectMap.entry(3, tradeSet(3)),
                    Int2ObjectMap.entry(4, tradeSet(4)),
                    Int2ObjectMap.entry(5, tradeSet(5))
            )));

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> addVillageHouses(server.registryAccess()));
    }

    private static ResourceKey<TradeSet> tradeSet(int level) {
        return ResourceKey.create(Registries.TRADE_SET, Etched.etchedPath("bard/level_" + level));
    }

    private static void addVillageHouses(RegistryAccess access) {
        Optional<Registry<StructureTemplatePool>> templateRegistryOptional = access.lookup(Registries.TEMPLATE_POOL);
        Optional<Registry<StructureProcessorList>> processorListRegistyOptional = access.lookup(Registries.PROCESSOR_LIST);

        if (templateRegistryOptional.isEmpty() || processorListRegistyOptional.isEmpty()) {
            return;
        }

        Registry<StructureTemplatePool> templatePools = templateRegistryOptional.get();
        Registry<StructureProcessorList> processorLists = processorListRegistyOptional.get();
        createVillagePiece(templatePools, processorLists, "plains", "bard_house", 1, 2, ProcessorLists.MOSSIFY_10_PERCENT, ProcessorLists.ZOMBIE_PLAINS);
        createVillagePiece(templatePools, processorLists, "desert", "bard_house", 1, 2, ProcessorLists.EMPTY, ProcessorLists.ZOMBIE_DESERT);
        createVillagePiece(templatePools, processorLists, "savanna", "bard_house", 1, 4, ProcessorLists.EMPTY, ProcessorLists.ZOMBIE_SAVANNA);
        createVillagePiece(templatePools, processorLists, "snowy", "bard_house", 1, 4, ProcessorLists.EMPTY, ProcessorLists.ZOMBIE_SNOWY);
        createVillagePiece(templatePools, processorLists, "taiga", "bard_house", 1, 4, ProcessorLists.MOSSIFY_10_PERCENT, ProcessorLists.ZOMBIE_TAIGA);
    }

    private static void createVillagePiece(Registry<StructureTemplatePool> templatePools, Registry<StructureProcessorList> processorLists, String village, String name, int houseId, int weight, ResourceKey<StructureProcessorList> normalProcessor, ResourceKey<StructureProcessorList> zombieProcessor) {
        Identifier pieceId = Etched.etchedPath("village/" + village + "/houses/" + village + "_" + name + "_" + houseId);
        addToPool(templatePools.getValue(Identifier.withDefaultNamespace("village/" + village + "/houses")), pieceId, processorLists.get(normalProcessor).orElse(null), weight);
        addToPool(templatePools.getValue(Identifier.withDefaultNamespace("village/" + village + "/zombie/houses")), pieceId, processorLists.get(zombieProcessor).orElse(null), weight);
    }

    private static void addToPool(@Nullable StructureTemplatePool pool, Identifier pieceId, @Nullable Holder<StructureProcessorList> processorList, int weight) {
        if (pool == null || processorList == null) {
            return;
        }

        StructurePoolElement piece = StructurePoolElement.legacy(pieceId.toString(), processorList).apply(StructureTemplatePool.Projection.RIGID);
        List<StructurePoolElement> templates = ((StructureTemplatePoolAccessor) pool).getTemplates();
        if (templates == null) {
            return;
        }

        for (int i = 0; i < weight; i++) {
            templates.add(piece);
        }
    }
}
