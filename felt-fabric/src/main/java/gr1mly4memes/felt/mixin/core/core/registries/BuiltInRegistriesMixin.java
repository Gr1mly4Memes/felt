package gr1mly4memes.felt.mixin.core.core.registries;

import io.papermc.paper.registry.PaperRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltinRegistryBuilder;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(BuiltinRegistryBuilder.class)
public class BuiltInRegistriesMixin {

    @Inject(
        method = "internalRegister(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/WritableRegistry;Lnet/minecraft/core/registries/BuiltinRegistryBuilder$RegistryBootstrap;)Lnet/minecraft/core/WritableRegistry;",
        at = @At("RETURN"),
        require = 1, expect = 1, allow = 1
    )
    private <T> void felt$registerApiRegistry(ResourceKey<? extends Registry<T>> name, WritableRegistry<T> registry,
                                                       @Coerce Object loader, CallbackInfoReturnable<WritableRegistry<T>> cir) {
        // RegistryBootstrap is private; only the actual registry instance is needed here.
        PaperRegistryAccess.instance().registerRegistry(cir.getReturnValue());
    }

    @Inject(method = "createContents()V", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void felt$initializeApiRegistries(CallbackInfo ci) {
        // Create the CraftRegistry wrappers before any loader can lock their reference holders.
        try {
            Class.forName(org.bukkit.Registry.class.getName());
        } catch (ClassNotFoundException ex) {
            throw new RuntimeException(ex);
        }
    }

    @WrapOperation(method = "internalRegister", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean felt$wrapRegistryLoader(List<Runnable> loaders, Object runnable, Operation<Boolean> add,
                                           @Local(argsOnly = true) ResourceKey<?> name) {
        Runnable decorated = () -> {
            ((Runnable) runnable).run();
            PaperRegistryAccess.instance().lockReferenceHolders(ResourceKey.createRegistryKey(name.identifier()));
        };
        return add.call(loaders, decorated);
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "freeze", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/Registry;freeze()Lnet/minecraft/core/Registry;"))
    private Registry<?> felt$compose(Registry<?> registry,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Registry<?>> original) {
        io.papermc.paper.registry.PaperRegistryListenerManager.INSTANCE.runFreezeListeners(
            registry.key(), gr1mly4memes.felt.mod.server.PaperRegistryHooks.staticConversions());
        return original.call(registry);
    }
}
