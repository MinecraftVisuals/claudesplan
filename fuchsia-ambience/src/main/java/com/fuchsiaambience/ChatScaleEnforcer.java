package com.fuchsiaambience;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

/**
 * Forces the "Chat Text Size" option to a fixed value.
 *
 * Another mod sets it to 95%, so we wait a few seconds after the game starts
 * and after every world/server join, then set it to our value so ours wins.
 */
public final class ChatScaleEnforcer {

    // ---- Easy settings to tweak -------------------------------------------
    /** 0.84 = 84%. The slider goes from 0.0 (0%) to 1.0 (100%). */
    private static final double TARGET_CHAT_SCALE = 0.84;
    /** How long to wait before applying (20 ticks = 1 second). 60 = 3 seconds. */
    private static final int DELAY_TICKS = 60;
    /**
     * false = set it once after the delay (you can still change it in the menu).
     * true  = keep re-checking every second and put it back to 84%.
     */
    private static final boolean KEEP_ENFORCING = false;
    // -----------------------------------------------------------------------

    /** -1 = not started, above 0 = counting down, 0 = finished. */
    private static int countdown = -1;
    private static int ticksSinceCheck = 0;

    private ChatScaleEnforcer() {
    }

    public static void register() {
        // First launch: start the timer once the game has finished starting.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> countdown = DELAY_TICKS);
        // Every time you join a world or server: start the timer again.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> countdown = DELAY_TICKS);

        ClientTickEvents.END_CLIENT_TICK.register(ChatScaleEnforcer::tick);
    }

    private static void tick(Minecraft client) {
        if (countdown > 0) {
            countdown--;
            if (countdown == 0) {
                apply(client);
                ticksSinceCheck = 0;
            }
            return;
        }

        if (KEEP_ENFORCING && countdown == 0 && ++ticksSinceCheck >= 20) {
            ticksSinceCheck = 0;
            apply(client);
        }
    }

    private static void apply(Minecraft client) {
        double current = client.options.chatScale().get();
        if (Math.abs(current - TARGET_CHAT_SCALE) > 0.0005) {
            client.options.chatScale().set(TARGET_CHAT_SCALE);
        }
    }
}
