package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.entity.data.DataTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^*
 * Every read of synced entity data (is it sneaking, invisible, on fire, a baby, what does it hold) takes a read
 * lock and looks the entry up in a hash map of boxed ids. Rendering asks several of these per entity per frame, and
 * mods that scan all entities for a flag ask many more. The ids are 0 to 31 and entries are only ever added, so an
 * entry is remembered in an array the first time it is read, and every read after that is one array access.
 ^/
@Mixin(DataTracker.class)
public class DataTrackerMixin {
    @Unique
    private final DataTracker.Entry[] celeritas$byId = new DataTracker.Entry[32];

    // Not required: the game runs the same without this, so a patched data tracker must not stop it from starting.
    @Inject(method = "getEntry", at = @At("HEAD"), cancellable = true, require = 0)
    private void celeritas$getEntry(int id, CallbackInfoReturnable<DataTracker.Entry> cir) {
        if (id >= 0 && id < this.celeritas$byId.length) {
            DataTracker.Entry entry = this.celeritas$byId[id];
            if (entry != null) {
                cir.setReturnValue(entry);
            }
        }
    }

    @Inject(method = "getEntry", at = @At("RETURN"), require = 0)
    private void celeritas$remember(int id, CallbackInfoReturnable<DataTracker.Entry> cir) {
        DataTracker.Entry entry = cir.getReturnValue();
        if (entry != null && id >= 0 && id < this.celeritas$byId.length) {
            this.celeritas$byId[id] = entry;
        }
    }
}
*///?}
