package gr1mly4memes.felt.mixin.core.world.item.crafting;

import com.google.common.collect.Multimap;
import gr1mly4memes.felt.bridge.core.world.item.crafting.RecipeManagerBridge;
import gr1mly4memes.felt.mod.FabricRecipeMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Map;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin_Fabric implements RecipeManagerBridge {

    @Override
    public RecipeMap bridge$platform$createRecipeMap(Multimap<RecipeType<?>, RecipeHolder<?>> byType, Map<ResourceKey<Recipe<?>>, RecipeHolder<?>> byKey) {
        return new FabricRecipeMap(byType, byKey);
    }
}
