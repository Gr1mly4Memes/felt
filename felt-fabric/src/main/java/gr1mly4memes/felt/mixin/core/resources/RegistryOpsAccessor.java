package gr1mly4memes.felt.mixin.core.resources;

import net.minecraft.core.HolderGetter;
import net.minecraft.resources.RegistryOps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RegistryOps.class)
public interface RegistryOpsAccessor {
    @Accessor("getterProvider")
    HolderGetter.Provider felt$lookupProvider();
}
