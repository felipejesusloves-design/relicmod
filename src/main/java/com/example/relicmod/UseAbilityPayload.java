package com.example.relicmod;

import net.fabricmc.fabric.api.networking.v1.PacketCodec;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UseAbilityPayload(boolean ultimate) implements CustomPayload {
    public static final Id<UseAbilityPayload> ID = new Id<>(Identifier.of(RelicMod.MOD_ID, "use_ability"));
    public static final PacketCodec<PacketByteBuf, UseAbilityPayload> CODEC = PacketCodec.of(
            (buf, payload) -> buf.writeBoolean(payload.ultimate()),
            buf -> new UseAbilityPayload(buf.readBoolean())
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
