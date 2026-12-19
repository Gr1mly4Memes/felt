package gr1mly4memes.felt.mixin.core.commands;

import com.mojang.brigadier.tree.CommandNode;
import gr1mly4memes.felt.mod.command.CommandContexts;
import io.papermc.paper.command.brigadier.BukkitPermissionPredicate;
import java.util.function.Predicate;
import net.minecraft.commands.CommandBox;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.PermissionSetSupplier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommandBox.class)
public abstract class CommandBoxMixin {
    @Shadow @Final private static Predicate<?> DEFAULT_ARGUMENT_PREDICATE;

    @Inject(method = "convertNodePermissionCheck", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private static <T extends PermissionSetSupplier> void felt$convertPluginCheck(Predicate<? extends PermissionSetSupplier> original,
                                                                                CallbackInfoReturnable<Predicate<T>> cir) {
        if (original instanceof PermissionProviderCheck<?> || original == DEFAULT_ARGUMENT_PREDICATE) {
            return;
        }
        if (original instanceof BukkitPermissionPredicate<?> bukkit) {
            cir.setReturnValue(bukkit.cast());
        } else {
            var predicate = (Predicate<CommandSourceStack>) original;
            cir.setReturnValue(context -> {
                var source = CommandContexts.source(context);
                return source != null && predicate.test(source);
            });
        }
    }

    @Inject(method = "canNodeRun", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private static void felt$testPluginCheck(CommandNode<? extends PermissionSetSupplier> node,
            PermissionSetSupplier context, CallbackInfoReturnable<Boolean> cir) {
        var requirement = node.getRequirement();
        if (requirement == DEFAULT_ARGUMENT_PREDICATE) {
            cir.setReturnValue(true);
        } else if (!(requirement instanceof PermissionProviderCheck<?>)) {
            cir.setReturnValue(((Predicate<PermissionSetSupplier>) requirement).test(context));
        }
    }

}
