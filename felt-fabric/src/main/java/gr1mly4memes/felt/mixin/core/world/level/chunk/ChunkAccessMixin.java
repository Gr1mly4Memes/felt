package gr1mly4memes.felt.mixin.core.world.level.chunk;

import gr1mly4memes.felt.bridge.core.world.chunk.ChunkAccessBridge;
import gr1mly4memes.felt.bridge.core.world.level.chunk.LevelChunkSectionBridge;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.CrashReportUtil;
import net.minecraft.ReportedException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer;
import org.bukkit.persistence.PersistentDataContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin implements BlockGetter, BiomeResolver, ChunkAccessBridge {

    // @formatter:off
    @Shadow public abstract int getMinY();
    @Shadow public abstract int getHeight();
    @Shadow public boolean isUnsaved() { return false; }
    @Shadow @Final protected LevelChunkSection[] sections;
    @Shadow @Final protected Map<BlockPos, CompoundTag> pendingBlockEntities;
    @Shadow @Final protected ChunkPos chunkPos;
    // @formatter:on


    private static final CraftPersistentDataTypeRegistry DATA_TYPE_REGISTRY = new CraftPersistentDataTypeRegistry();

    public DirtyCraftPersistentDataContainer persistentDataContainer = new DirtyCraftPersistentDataContainer(DATA_TYPE_REGISTRY);

    @Inject(method = "tryMarkSaved", cancellable = true, at = @At("RETURN"))
    private void felt$tryMarkSaved(CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof net.minecraft.world.level.chunk.LevelChunk chunk
            && (Object)chunk.getBlockTicks() instanceof ca.spottedleaf.moonrise.patches.chunk_system.ticks.ChunkSystemLevelChunkTicks blocks
            && (Object)chunk.getFluidTicks() instanceof ca.spottedleaf.moonrise.patches.chunk_system.ticks.ChunkSystemLevelChunkTicks fluids) {
            if (blocks.moonrise$isDirty(chunk.getLevel().getGameTime()) || fluids.moonrise$isDirty(chunk.getLevel().getGameTime())) cir.setReturnValue(true);
            blocks.moonrise$clearDirty();
            fluids.moonrise$clearDirty();
        }
        if (this.persistentDataContainer.dirty()) {
            this.persistentDataContainer.dirty(false);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isUnsaved", cancellable = true, at = @At("RETURN"))
    private void felt$isDirty(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(cir.getReturnValueZ() || this.persistentDataContainer.dirty());
    }

    @Override
    public PersistentDataContainer bridge$getPersistentDataContainer() {
        return this.persistentDataContainer;
    }

    public void setBiome(int x, int y, int z, Holder<Biome> biome) {
        try {
            int clampedY = Math.clamp(y, this.getMinY(), this.getMaxY());
            int section = this.getSectionIndex(clampedY);
            ((LevelChunkSectionBridge) this.sections[section]).bridge$setBiome(
                QuartPos.fromBlock(x) & 3, QuartPos.fromBlock(clampedY) & 3, QuartPos.fromBlock(z) & 3, biome);
        } catch (Throwable throwable) {
            CrashReport crashreport = CrashReport.forThrowable(throwable, "Setting biome");
            CrashReportCategory crashreportsystemdetails = crashreport.addCategory("Biome being set");

            crashreportsystemdetails.setDetail("Location", () -> {
                return CrashReportUtil.formatLocation(this, x, y, z);
            });
            throw new ReportedException(crashreport);
        }
    }

    public void setNoiseBiome(int x, int y, int z, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome) {
        this.setBiome(QuartPos.toBlock(x), QuartPos.toBlock(y), QuartPos.toBlock(z), biome);
    }

}
