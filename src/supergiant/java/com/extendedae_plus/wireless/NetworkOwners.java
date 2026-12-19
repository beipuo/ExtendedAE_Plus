package com.extendedae_plus.wireless;

import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

/** FTBLib 5 is optional. A player without a valid team keeps a private namespace. */
final class NetworkOwners {
    private static final TeamLookup LOOKUP = load();

    private NetworkOwners() {}

    static String group(UUID player) {
        if (player == null) {
            return "public";
        }
        if (LOOKUP != null) {
            try {
                Object universe = LOOKUP.universe.invoke(null);
                if (universe != null) {
                    Object member = LOOKUP.player.invoke(universe, player);
                    Object team = member == null ? null : LOOKUP.team.get(member);
                    if (team != null && (boolean) LOOKUP.valid.invoke(team)) {
                        return "team:" + LOOKUP.uid.invoke(team);
                    }
                }
            } catch (ReflectiveOperationException ignored) {
                // Universe may already be closed during shutdown.
            }
        }
        return "player:" + player;
    }

    private static TeamLookup load() {
        if (!Loader.isModLoaded("ftblib")) {
            return null;
        }
        try {
            var universe = Class.forName("com.feed_the_beast.ftblib.lib.data.Universe");
            var getPlayer = universe.getMethod("getPlayer", UUID.class);
            var team = getPlayer.getReturnType().getField("team");
            return new TeamLookup(universe.getMethod("get"), getPlayer, team,
                    team.getType().getMethod("isValid"), team.getType().getMethod("getUID"));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    private record TeamLookup(Method universe, Method player, Field team, Method valid, Method uid) {}
}
