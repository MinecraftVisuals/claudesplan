package com.fuchsiaambience;

import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.EndRodParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;

public class FuchsiaAmbienceClient implements ClientModInitializer {

    // ---- Easy settings to tweak -------------------------------------------
    // A particle lives roughly 3 seconds (~65 ticks), so the number of particles
    // you see at once is about (spawns per tick x 65). Raise numbers for denser,
    // lower them if your FPS drops.

    // CLOSE particles: EXTRA stars packed around you. Only inside CLOSE_RADIUS.
    /** Extra particles per tick inside the close radius. */
    private static final int CLOSE_SPAWNS_PER_TICK = 25;
    /** Radius (blocks) of the extra-dense bubble around you. */
    private static final double CLOSE_RADIUS = 15.0;

    // NEAR particles: a cloud around you (works underground / in caves too).
    /** New particles per tick (20 ticks = 1 second) near the player. */
    private static final int NEAR_SPAWNS_PER_TICK = 15;
    /** How far from the player the near particles can appear (blocks). */
    private static final double NEAR_RADIUS = 24.0;
    /** Vertical range relative to YOU / the camera (blocks). Negative = below. */
    private static final double NEAR_MIN_HEIGHT = -8.0;
    private static final double NEAR_MAX_HEIGHT = 8.0;

    // VOLUME particles: clusters spread in a 3D cylinder around you, so they
    // exist UNDERGROUND and in freecam too (they don't care about the surface).
    /** Clusters per tick in the 3D volume. */
    private static final int VOLUME_CLUSTERS_PER_TICK = 8;
    /** Volume reaches this far up and down from you / the camera (blocks). */
    private static final double VOLUME_HALF_HEIGHT = 32.0;

    // MID particles: a thick band following the terrain (above-ground fill).
    /** Clusters spawned per tick in the mid band. */
    private static final int MID_CLUSTERS_PER_TICK = 10;
    /** How far the mid band reaches (blocks). */
    private static final double MID_MAX_RADIUS = 96.0;

    // FAR particles: a lighter band out to the edge of your render distance.
    /** Clusters spawned per tick in the far band. */
    private static final int FAR_CLUSTERS_PER_TICK = 12;
    /** Never spawn further than this (blocks). Your render distance also limits it. */
    private static final double FAR_MAX_RADIUS = 192.0;

    // CLUSTERS: mid/far/volume particles spawn in little groups.
    /** Particles per cluster. */
    private static final int CLUSTER_SIZE = 6;
    /** How tightly a cluster is packed (blocks). Smaller = tighter groups. */
    private static final double CLUSTER_SPREAD = 4.0;

    /** Height above the ground surface where mid/far particles appear (blocks). */
    private static final double MIN_HEIGHT_ABOVE_GROUND = 0.5;
    private static final double MAX_HEIGHT_ABOVE_GROUND = 8.0;

    /** How fast particles start drifting. Higher = they travel further. */
    private static final double DRIFT_SPEED = 0.03;

    // SIZES: every star gets a random size. Squaring the random number makes
    // most stars small and a few big (looks more natural than an even mix).
    private static final float MIN_SCALE = 0.4f;
    private static final float MAX_SCALE = 2.2f;

    // TRAILS: 1 out of every TRAIL_ONE_IN stars is a "shooting star" with a tail.
    private static final int TRAIL_ONE_IN = 9;
    /** Extra particles that make up the tail. More = longer/smoother tail, lower FPS. */
    private static final int TRAIL_DOTS = 8;
    /** Gap between tail dots (blocks, multiplied by the star's size). */
    private static final double TRAIL_SPACING = 0.12;
    /** Shooting-star speed. Higher = it travels further before fading. */
    private static final double TRAIL_SPEED = 0.35;
    // -----------------------------------------------------------------------

    @Override
    public void onInitializeClient() {
        // Gives the particle end-rod style movement. The look comes from our own texture.
        ParticleFactoryRegistry.getInstance().register(FuchsiaAmbience.FUCHSIA_GLOW, EndRodParticle.Provider::new);

        // Forces chat text size to 84% a few seconds after launch and after every join.
        ChatScaleEnforcer.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientLevel level = client.level;
            if (level == null || client.player == null || client.isPaused()) {
                return;
            }

            // Spawn around the CAMERA, not the player body. In freecam (or a spectator
            // camera) the camera can be somewhere totally different from the player.
            Entity cam = client.getCameraEntity() != null ? client.getCameraEntity() : client.player;
            double cx = cam.getX();
            double cy = cam.getEyeY();
            double cz = cam.getZ();

            ThreadLocalRandom random = ThreadLocalRandom.current();

            for (int i = 0; i < CLOSE_SPAWNS_PER_TICK; i++) {
                spawnInSphere(client, random, cx, cy, cz, CLOSE_RADIUS);
            }

            for (int i = 0; i < NEAR_SPAWNS_PER_TICK; i++) {
                spawnNear(client, random, cx, cy, cz);
            }

            double renderRadius = client.options.renderDistance().get() * 16.0;
            double midMax = Math.min(MID_MAX_RADIUS, renderRadius);
            double farMax = Math.min(FAR_MAX_RADIUS, renderRadius);

            // 3D volume: works underground / freecam. Ignores terrain completely.
            for (int i = 0; i < VOLUME_CLUSTERS_PER_TICK; i++) {
                spawnClusterInVolume(client, level, random, cx, cy, cz, NEAR_RADIUS, midMax);
            }

            // Surface-following bands (nice for looking across the landscape).
            for (int i = 0; i < MID_CLUSTERS_PER_TICK; i++) {
                spawnClusterOnTerrain(client, level, random, cx, cz, NEAR_RADIUS, midMax);
            }

            if (farMax > midMax) {
                for (int i = 0; i < FAR_CLUSTERS_PER_TICK; i++) {
                    spawnClusterOnTerrain(client, level, random, cx, cz, midMax, farMax);
                }
            }
        });
    }

    /** Extra-dense bubble: uniformly random point inside a sphere around the camera. */
    private static void spawnInSphere(Minecraft client, ThreadLocalRandom random,
                                      double cx, double cy, double cz, double radius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double up = random.nextDouble() * 2.0 - 1.0;                 // -1..1 = straight down..up
        double r = radius * Math.cbrt(random.nextDouble());          // cbrt = even spread through the volume
        double flat = Math.sqrt(1.0 - up * up);
        spawnStar(client, random,
                cx + Math.cos(angle) * flat * r,
                cy + up * r,
                cz + Math.sin(angle) * flat * r);
    }

    private static void spawnNear(Minecraft client, ThreadLocalRandom random,
                                  double cx, double cy, double cz) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        // sqrt makes the particles spread evenly across the circle instead of bunching at the middle
        double radius = NEAR_RADIUS * Math.sqrt(random.nextDouble());
        double y = cy + NEAR_MIN_HEIGHT + random.nextDouble() * (NEAR_MAX_HEIGHT - NEAR_MIN_HEIGHT);
        spawnStar(client, random, cx + Math.cos(angle) * radius, y, cz + Math.sin(angle) * radius);
    }

    /**
     * Picks a random spot in a flat ring around the camera, anywhere between
     * (cy - VOLUME_HALF_HEIGHT) and (cy + VOLUME_HALF_HEIGHT), and fills it with a cluster.
     * No heightmap involved, so this works inside caves and below the surface.
     */
    private static void spawnClusterInVolume(Minecraft client, ClientLevel level, ThreadLocalRandom random,
                                             double cx, double cy, double cz,
                                             double minRadius, double maxRadius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double radius = Math.sqrt(minRadius * minRadius
                + random.nextDouble() * (maxRadius * maxRadius - minRadius * minRadius));
        double centerX = cx + Math.cos(angle) * radius;
        double centerZ = cz + Math.sin(angle) * radius;
        double centerY = cy + (random.nextDouble() * 2.0 - 1.0) * VOLUME_HALF_HEIGHT;

        if (!level.hasChunk(Mth.floor(centerX) >> 4, Mth.floor(centerZ) >> 4)) {
            return;
        }
        spawnClusterAt(client, random, centerX, centerY, centerZ);
    }

    /**
     * Picks a random spot on the terrain between minRadius and maxRadius from the camera
     * and spawns a small group of particles packed around it.
     */
    private static void spawnClusterOnTerrain(Minecraft client, ClientLevel level, ThreadLocalRandom random,
                                              double cx, double cz, double minRadius, double maxRadius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        // Picking the radius this way spreads clusters evenly over the ring's area.
        double radius = Math.sqrt(minRadius * minRadius
                + random.nextDouble() * (maxRadius * maxRadius - minRadius * minRadius));
        double centerX = cx + Math.cos(angle) * radius;
        double centerZ = cz + Math.sin(angle) * radius;

        int blockX = Mth.floor(centerX);
        int blockZ = Mth.floor(centerZ);

        // Skip spots where the chunk isn't loaded yet, so we never read a fake ground height.
        if (!level.hasChunk(blockX >> 4, blockZ >> 4)) {
            return;
        }

        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
        double centerY = ground + MIN_HEIGHT_ABOVE_GROUND
                + random.nextDouble() * (MAX_HEIGHT_ABOVE_GROUND - MIN_HEIGHT_ABOVE_GROUND);
        spawnClusterAt(client, random, centerX, centerY, centerZ);
    }

    private static void spawnClusterAt(Minecraft client, ThreadLocalRandom random,
                                       double centerX, double centerY, double centerZ) {
        for (int i = 0; i < CLUSTER_SIZE; i++) {
            spawnStar(client, random,
                    centerX + (random.nextDouble() - 0.5) * 2.0 * CLUSTER_SPREAD,
                    centerY + (random.nextDouble() - 0.5) * CLUSTER_SPREAD,
                    centerZ + (random.nextDouble() - 0.5) * 2.0 * CLUSTER_SPREAD);
        }
    }

    /**
     * Spawns ONE star at the given spot with a random size. Every TRAIL_ONE_IN-th star
     * (on average) is a shooting star: it flies in a straight line with a tail of
     * shrinking particles behind it.
     */
    private static void spawnStar(Minecraft client, ThreadLocalRandom random, double x, double y, double z) {
        float roll = random.nextFloat();
        float scale = MIN_SCALE + (MAX_SCALE - MIN_SCALE) * roll * roll;

        if (random.nextInt(TRAIL_ONE_IN) != 0) {
            // Normal star. Uses the particle engine directly so we can set the size.
            // (Also skips the vanilla 32-block particle distance limit, so far stars show up.)
            addParticle(client, x, y, z, drift(random), drift(random) - DRIFT_SPEED * 0.2, drift(random), scale);
            return;
        }

        // Shooting star: pick a random flight direction.
        double theta = random.nextDouble() * Math.PI * 2.0;
        double up = (random.nextDouble() * 2.0 - 1.0) * 0.6;
        double flat = Math.sqrt(1.0 - up * up);
        double dx = Math.cos(theta) * flat;
        double dy = up;
        double dz = Math.sin(theta) * flat;

        double vx = dx * TRAIL_SPEED;
        double vy = dy * TRAIL_SPEED;
        double vz = dz * TRAIL_SPEED;

        // Head: biggest and brightest.
        addParticle(client, x, y, z, vx, vy, vz, scale * 1.3f);

        // Tail: same velocity as the head so it stays in a straight line behind it.
        // Each dot is smaller than the one before it.
        for (int i = 1; i <= TRAIL_DOTS; i++) {
            double back = i * TRAIL_SPACING * scale;
            float taper = 1.0f - (float) i / (TRAIL_DOTS + 1);
            addParticle(client, x - dx * back, y - dy * back, z - dz * back, vx, vy, vz,
                    scale * (0.25f + 0.85f * taper));
        }
    }

    private static void addParticle(Minecraft client, double x, double y, double z,
                                    double vx, double vy, double vz, float scale) {
        Particle particle = client.particleEngine.createParticle(FuchsiaAmbience.FUCHSIA_GLOW, x, y, z, vx, vy, vz);
        if (particle != null) {
            particle.scale(scale);
        }
    }

    private static double drift(ThreadLocalRandom random) {
        return (random.nextDouble() - 0.5) * DRIFT_SPEED;
    }
}
