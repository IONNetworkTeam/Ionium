package org.taumc.celeritas.impl.render.particle;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.entity.particle.ParticleType;
import org.taumc.celeritas.impl.IoniumConfig;

// -Dionium.debug.particleLoad=3000 keeps that many particles alive around the player and prints, every three
// seconds, what drawing and ticking them cost, while it switches between vanilla, fastParticles without culling
// and fastParticles with culling. For measuring the particle code without a server that sends particles.
public final class ParticleDebug {
    private static final int LOAD = Integer.getInteger("ionium.debug.particleLoad", 0);
    public static final boolean ENABLED = LOAD > 0;

    // With -Dionium.debug.particleVerify=true as well, every particle is drawn the vanilla way and the fast way and the
    // bytes of the two are compared, instead of timing the modes.
    public static final boolean VERIFY = ENABLED && Boolean.getBoolean("ionium.debug.particleVerify");
    private static long verified, mismatched;

    private static final ParticleType[] TYPES = {ParticleType.CRIT, ParticleType.SMOKE_NORMAL, ParticleType.FLAME,
            ParticleType.SPELL_MOB, ParticleType.BLOCK_CRACK, ParticleType.CLOUD, ParticleType.REDSTONE,
            ParticleType.ENCHANTMENT_TABLE, ParticleType.ITEM_CRACK, ParticleType.PORTAL, ParticleType.LAVA,
            ParticleType.WATER_SPLASH, ParticleType.EXPLOSION_NORMAL, ParticleType.SNOWBALL, ParticleType.HEART,
            ParticleType.FIREWORKS_SPARK};
    private static final String[] MODES = {"vanilla", "fast", "fast+cull"};
    private static final int PHASE_TICKS = 60;

    private static final java.util.Random RANDOM = new java.util.Random(11);
    private static int mode;
    private static int phaseTicks;
    private static long renderStart, renderNanos, tickStart, tickNanos, drawStart, drawNanos;
    private static int frames, ticks;
    private static long particleTicks;

    private ParticleDebug() {
    }

    public static void renderStart() {
        renderStart = System.nanoTime();
    }

    public static void renderEnd() {
        renderNanos += System.nanoTime() - renderStart;
        frames++;
    }

    // Around the draw call of one particle layer, to tell the time spent building vertices from the time in the driver.
    public static void drawStart() {
        drawStart = System.nanoTime();
    }

    public static void drawEnd() {
        drawNanos += System.nanoTime() - drawStart;
    }

    public static void tickStart() {
        tickStart = System.nanoTime();
    }

    public static void tickEnd() {
        tickNanos += System.nanoTime() - tickStart;
        ticks++;
    }

    public static void renderBothWays(net.minecraft.client.entity.particle.Particle particle, com.mojang.blaze3d.vertex.BufferBuilder builder,
                                      net.minecraft.entity.Entity camera, float tickDelta, float dx, float dy, float dz, float forwards,
                                      float sideways) {
        ParticleQuadSink sink = (ParticleQuadSink) builder;
        int start = sink.ionium$vertexCount();
        IoniumConfig.FAST_PARTICLES = true;
        particle.render(builder, camera, tickDelta, dx, dy, dz, forwards, sideways);
        int length = (sink.ionium$vertexCount() - start) * 28;
        byte[] fast = new byte[length];
        for (int i = 0; i < length; i++) {
            fast[i] = sink.ionium$buffer().get(start * 28 + i);
        }
        sink.ionium$setVertexCount(start);
        IoniumConfig.FAST_PARTICLES = false;
        particle.render(builder, camera, tickDelta, dx, dy, dz, forwards, sideways);
        IoniumConfig.FAST_PARTICLES = true;
        boolean same = (sink.ionium$vertexCount() - start) * 28 == length;
        for (int i = 0; same && i < length; i++) {
            same = fast[i] == sink.ionium$buffer().get(start * 28 + i);
        }
        verified++;
        if (!same && mismatched++ < 10) {
            System.out.println("[Ionium] particle differs: " + particle);
        }
    }

    // Once per client tick, before the particles tick.
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.world == null || minecraft.player == null || minecraft.particleManager == null) {
            return;
        }
        int count = Integer.parseInt(minecraft.particleManager.getParticlesDebugInfo());
        particleTicks += count;
        for (int missing = Math.min(LOAD - count, Math.max(LOAD / 10, 1)); missing > 0; missing--) {
            ParticleType type = TYPES[RANDOM.nextInt(TYPES.length)];
            double x = minecraft.player.x + (RANDOM.nextDouble() - 0.5) * 24.0;
            double y = minecraft.player.y + 1.0 + (RANDOM.nextDouble() - 0.5) * 12.0;
            double z = minecraft.player.z + (RANDOM.nextDouble() - 0.5) * 24.0;
            if (type == ParticleType.BLOCK_CRACK || type == ParticleType.ITEM_CRACK) {
                minecraft.particleManager.addParticle(type.getId(), x, y, z, 0.0, 0.0, 0.0, 1);
            } else {
                minecraft.particleManager.addParticle(type.getId(), x, y, z, 0.0, 0.0, 0.0);
            }
        }
        if (++phaseTicks >= PHASE_TICKS) {
            if (VERIFY) {
                System.out.println("[Ionium] particles drawn both ways: " + verified + ", different: " + mismatched);
                phaseTicks = 0;
                return;
            }
            System.out.println("[Ionium] particles " + MODES[mode] + ": " + (particleTicks / Math.max(ticks, 1)) + " alive, build "
                    + ((renderNanos - drawNanos) / 1000 / Math.max(frames, 1)) + " us/frame, driver " + (drawNanos / 1000 / Math.max(frames, 1))
                    + " us/frame over " + frames + " frames, tick "
                    + (tickNanos / 1000 / Math.max(ticks, 1)) + " us/tick");
            phaseTicks = 0;
            renderNanos = tickNanos = drawNanos = particleTicks = 0;
            frames = ticks = 0;
            mode = (mode + 1) % MODES.length;
            IoniumConfig.FAST_PARTICLES = mode != 0;
            FastParticles.cull = mode == 2;
        }
    }
}
*///?}
