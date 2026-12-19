package gr1mly4memes.felt.mixin.core.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import gr1mly4memes.felt.mod.command.CommandContexts;
import net.minecraft.commands.suggestions.CustomSuggestion;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CustomSuggestion.class)
public interface CustomSuggestionMixin {
    @Inject(method = "castOrThrow", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <T> void felt$wrapPluginSuggestions(SuggestionProvider<T> original,
            CallbackInfoReturnable<CustomSuggestion.BrigadierWrapper<T>> cir) {
        if (original instanceof CustomSuggestion.BrigadierWrapper<?>) {
            return;
        }
        cir.setReturnValue(new CustomSuggestion.BrigadierWrapper<>((ServerOnlyCustomSuggestion) (server, context, builder) -> {
            var source = CommandContexts.source(context.getSource());
            return source == null ? Suggestions.empty() : original.getSuggestions(((CommandContext) context).copyFor(source), builder);
        }));
    }
}
