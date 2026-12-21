package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.common.recipe.MusicDiscCloningRecipe;
import gg.moonflower.etched.common.recipe.MusicLabelDyeRecipe;
import gg.moonflower.etched.common.recipe.MusicLabelMergeRecipe;
import gg.moonflower.etched.core.Etched;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;

public class EtchedRecipes {

    public static final RecipeSerializer<MusicLabelMergeRecipe> COMPLEX_MUSIC_LABEL = register("merge_music_label", MusicLabelMergeRecipe.SERIALIZER);
    public static final RecipeSerializer<MusicDiscCloningRecipe> CLONE_MUSIC_DISC = register("music_disc_cloning", MusicDiscCloningRecipe.SERIALIZER);
    public static final RecipeSerializer<MusicLabelDyeRecipe> DYE_MUSIC_LABEL = register("dye_music_label", MusicLabelDyeRecipe.SERIALIZER);

    public static void init() {
    }

    private static <T extends RecipeSerializer<?>> T register(String id, T serializer) {
        return Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Etched.etchedPath(id), serializer);
    }
}
