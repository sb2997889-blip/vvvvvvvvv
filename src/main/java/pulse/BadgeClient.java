package pulse;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import java.util.*;

public class BadgeClient {
    private static final Set<UUID> users = new HashSet<>();
    private static boolean sent;

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Badge.Users.ID, (payload, context) -> {
            users.clear();
            users.addAll(payload.list());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { users.clear(); sent = false; });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!sent && mc.player != null && ClientPlayNetworking.canSend(Badge.Hello.ID)) {
                ClientPlayNetworking.send(new Badge.Hello());
                sent = true;
            }
        });
    }
    public static boolean has(UUID id) {
        var p = MinecraftClient.getInstance().player;
        return users.contains(id) || p != null && p.getUuid().equals(id);
    }
}
