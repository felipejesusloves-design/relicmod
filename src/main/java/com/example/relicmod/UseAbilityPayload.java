package com.example.relicmod;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UseAbilityPayload(boolean ultimate) implements CustomPayload {
    public static final Id<UseAbilityPayload> ID = new Id<>(Identifier.of(RelicMod.MOD_ID, "use_ability"));
    public static final PacketCodec<PacketByteBuf, UseAbilityPayload> CODEC = PacketCodec.of(
            (abilityPayload, buffer) -> buffer.writeBoolean(abilityPayload.ultimate()),
            buffer -> new UseAbilityPayload(buffer.readBoolean())
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
