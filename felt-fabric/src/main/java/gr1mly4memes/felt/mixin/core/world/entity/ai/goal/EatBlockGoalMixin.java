package gr1mly4memes.felt.mixin.core.world.entity.ai.goal;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EatBlockGoal.class)
public class EatBlockGoalMixin {

    @Shadow @Final private Mob mob;

    @Inject(method = "tick", cancellable = true, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private void felt$eatPlant(CallbackInfo ci, @Local(ordinal = 0) BlockPos pos) {
        if (!CraftEventFactory.callEntityChangeBlockEvent(this.mob, pos, Blocks.AIR.defaultBlockState(), false)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", cancellable = true, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/LevelEvent;playParticlesAndSoundDestroyBlock(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void felt$eatGrassBlock(CallbackInfo ci, @Local(ordinal = 1) BlockPos pos) {
        if (!CraftEventFactory.callEntityChangeBlockEvent(this.mob, pos, Blocks.DIRT.defaultBlockState(), false)) {
            ci.cancel();
        }
    }
}
