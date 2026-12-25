package com.russoviller.cryogenic.client.bridge;

import com.russoviller.cryogenic.client.api.Ref;

/**
 * What the player is aiming at, for the Launcher's touch controls (config "aim=1"): a tap hits a mob, places a block or uses
 * something, and holding breaks the block or uses the item in hand (food, bow, shield...). Sent as "A" lines, only when it changes.
 */
final class Aim {
    static final Aim INSTANCE = new Aim();

    static final String AIR = "air", BLOCK = "block", HIT = "hit", USE = "use", UNKNOWN = "unknown";

    volatile boolean on;
    private String sent = "";
    private long last;
    private int failures;
    private boolean oldDuration;

    private Aim() {}

    /** End of a frame, on the game thread. */
    void onFrame() {
        if (!on || Bridge.minecraftClass == null) return;
        long now = System.currentTimeMillis();
        if (now - last < 25L) return;
        last = now;
        String target = UNKNOWN;
        boolean holds = false;
        try {
            Ref minecraft = RefImpl.ofType(Bridge.minecraftClass).call("getInstance");
            Ref player = minecraft.get("player");
            if (player.exists()) {
                Ref stack = player.call("getMainHandItem");
                target = target(minecraft.get("hitResult"), stack);
                holds = usable(stack, player);
            }
            failures = 0;
        } catch (Throwable t) {
            //uma versão sem esses nomes: o toque volta ao modo simples, e o jogo segue
            if (++failures >= 20) {
                on = false;
                Bridge.log("Touch target not available on this version: " + t);
            }
        }
        String state = target + (holds ? "+" : "");
        if (state.equals(sent)) return;
        sent = state;
        if (Bridge.link != null) Bridge.link.sendAim(target, holds);
    }

    private String target(Ref hit, Ref stack) {
        if (!hit.exists()) return AIR;
        Object type = hit.call("getType").raw();
        String name = type instanceof Enum ? ((Enum<?>) type).name() : String.valueOf(type);
        if ("BLOCK".equals(name)) return BLOCK;
        if (!"ENTITY".equals(name)) return AIR;
        return kindOf(hit.call("getEntity"), stack);
    }

    /** Mobs are hit; traders, mounts, frames, stands and animals waiting for the food in hand are used. */
    static String kindOf(Ref entity, Ref stack) {
        if (!entity.exists()) return AIR;
        if (!is(entity, "net.minecraft.world.entity.LivingEntity")) return is(entity, "net.minecraft.world.entity.boss.enderdragon.EndCrystal") ? HIT : USE;
        if (is(entity, "net.minecraft.world.item.trading.Merchant") || is(entity, "net.minecraft.world.entity.PlayerRideable")
            || is(entity, "net.minecraft.world.entity.decoration.ArmorStand")) return USE;
        if (stack.exists() && is(entity, "net.minecraft.world.entity.animal.Animal")) {
            try {
                if (entity.call("isFood", stack.raw()).asBoolean(false)) return USE;
            } catch (Throwable ignored) {}
        }
        return HIT;
    }

    /** A class that this version does not have is simply not it. */
    private static boolean is(Ref entity, String type) {
        try { return entity.is(type); } catch (Throwable t) { return false; }
    }

    private boolean usable(Ref stack, Ref player) {
        if (!stack.exists() || stack.call("isEmpty").asBoolean(true)) return false;
        if (!oldDuration) {
            try {
                return stack.call("getUseDuration", player.raw()).asInt(0) > 0;
            } catch (Throwable t) {
                oldDuration = true;
            }
        }
        try { return stack.call("getUseDuration").asInt(0) > 0; } catch (Throwable t) { return false; }
    }
}
