package pulse;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import java.util.*;

/** Серверная часть: сообщает игрокам, у кого стоит HealVisuals. */
public class Badge implements ModInitializer {
    public record Hello() implements CustomPayload {
        public static final Id<Hello> ID = new Id<>(Identifier.of("healvisuals", "hello"));
        public static final PacketCodec<RegistryByteBuf, Hello> CODEC = PacketCodec.unit(new Hello());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record Users(List<UUID> list) implements CustomPayload {
        public static final Id<Users> ID = new Id<>(Identifier.of("healvisuals", "users"));
        public static final PacketCodec<RegistryByteBuf, Users> CODEC =
                PacketCodec.tuple(Uuids.PACKET_CODEC.collect(PacketCodecs.toList()), Users::list, Users::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Set<UUID> users = new HashSet<>();

    @Override public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(Hello.ID, Hello.CODEC);
        PayloadTypeRegistry.playS2C().register(Users.ID, Users.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Hello.ID, (payload, context) -> {
            users.add(context.player().getUuid());
            broadcast(context.server());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (users.remove(handler.player.getUuid())) broadcast(server);
        });
    }
    private static void broadcast(MinecraftServer server) {
        var packet = new Users(List.copyOf(users));
        for (var player : server.getPlayerManager().getPlayerList())
            if (ServerPlayNetworking.canSend(player, Users.ID)) ServerPlayNetworking.send(player, packet);
    }
}
