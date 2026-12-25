package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Utils;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.world.BulkBlockUpdates;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.FutureTask;

/^*
 * Once per frame the client runs the tasks other threads queued for it, which is mostly packets. Vanilla keeps the
 * queue locked until the last of them is done. The network thread needs that lock to queue the next packet, so while
 * the client works through a lot of them it reads nothing, not even the keep alive packets it would answer on its
 * own, and the server drops the player. Here the tasks are taken out first and run without the lock.
 ^/
@Mixin(Minecraft.class)
public class MinecraftTaskQueueMixin {
    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    public ClientWorld world;

    @Unique
    private final Queue<FutureTask<?>> celeritas$takenTasks = new ArrayDeque<>();

    /^* The condition of the vanilla loop, evaluated with the queue locked. Nothing is left for the loop to do. ^/
    @Redirect(method = "runGame", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z", ordinal = 0))
    private boolean celeritas$takeTasks(Queue<FutureTask<?>> tasks) {
        this.celeritas$takenTasks.addAll(tasks);
        tasks.clear();
        return true;
    }

    /^* Right after the loop. Tasks that arrive from here on wait for the next frame, as they do in vanilla. ^/
    @Inject(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiler/Profiler;pop()V", ordinal = 0))
    private void celeritas$runTasks(CallbackInfo ci) {
        if (this.celeritas$takenTasks.isEmpty()) {
            return;
        }
        BulkBlockUpdates.beginBatch();
        try {
            FutureTask<?> task;
            while ((task = this.celeritas$takenTasks.poll()) != null) {
                Utils.run(task, LOGGER);
            }
        } finally {
            BulkBlockUpdates.endBatch(this.world);
        }
    }
}
*///?}
