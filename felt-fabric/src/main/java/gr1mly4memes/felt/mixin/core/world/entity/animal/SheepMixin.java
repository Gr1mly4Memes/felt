package gr1mly4memes.felt.mixin.core.world.entity.animal;

import gr1mly4memes.felt.bridge.core.server.level.ServerPlayerBridge;
import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Sheep;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.event.entity.SheepRegrowWoolEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.world.entity.animal.sheep.Sheep.class)
public abstract class SheepMixin extends AnimalMixin {

    @Decorate(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/sheep/Sheep;setColor(Lnet/minecraft/world/item/DyeColor;)V"))
    private void felt$dyeWool(net.minecraft.world.entity.animal.sheep.Sheep sheep, DyeColor color, Player player) throws Throwable {
        SheepDyeWoolEvent event = new SheepDyeWoolEvent((Sheep) this.getBukkitEntity(),
            org.bukkit.DyeColor.getByWoolData((byte) color.getId()), ((ServerPlayerBridge) player).bridge$getBukkitEntity());
        if (!event.callEvent()) {
            DecorationOps.cancel().invoke((InteractionResult) InteractionResult.PASS);
            return;
        }
        DecorationOps.callsite().invoke(sheep, DyeColor.byId(event.getColor().getWoolData()));
    }

    //Force drop handler moved to PSI

    @Inject(method = "ate", cancellable = true, at = @At("HEAD"))
    private void felt$regrow(CallbackInfo ci) {
        SheepRegrowWoolEvent event = new SheepRegrowWoolEvent((Sheep) this.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

}
