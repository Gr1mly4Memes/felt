package gr1mly4memes.felt.mixin.core.world.entity.animal.nautilus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import gr1mly4memes.felt.bridge.core.entity.EntityBridge;
import gr1mly4memes.felt.bridge.core.world.IInventoryBridge;
import gr1mly4memes.felt.bridge.core.world.entity.LivingEntityBridge;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.inventory.InventoryHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractNautilus.class)
public abstract class AbstractNautilusMixin {
    @Inject(method = "applyEffects", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private void felt$breathEffectCause(Level level, CallbackInfo ci, @Local Player passenger) {
        ((LivingEntityBridge) passenger).bridge$pushEffectCause(EntityPotionEffectEvent.Cause.NAUTILUS);
    }

    @ModifyExpressionValue(method = "tryToTame", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
    private int felt$allowTaming(int roll, @Local(argsOnly = true) Player player) {
        if (roll == 0 && CraftEventFactory.callEntityTameEvent((AbstractNautilus) (Object) this, player).isCancelled()) {
            return 1;
        }
        return roll;
    }

    @ModifyExpressionValue(method = "createInventory", at = @At(value = "NEW", target = "(I)Lnet/minecraft/world/SimpleContainer;"))
    private SimpleContainer felt$inventoryOwner(SimpleContainer inventory) {
        ((IInventoryBridge) inventory).setOwner((InventoryHolder) ((EntityBridge) this).bridge$getBukkitEntity());
        return inventory;
    }
}
