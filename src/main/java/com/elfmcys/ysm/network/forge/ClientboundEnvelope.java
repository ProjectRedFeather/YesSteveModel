package com.elfmcys.ysm.network.forge;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.network.NetworkPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class ClientboundEnvelope extends ForgeEnvelope {
    public static final CustomPacketPayload.Type<ClientboundEnvelope> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "clientbound"));

    public ClientboundEnvelope(ForgeMessageBinding<?> binding, NetworkPayload<?> payload, boolean outbound) {
        super(binding, payload, outbound);
    }

    @Override
    public CustomPacketPayload.Type<ClientboundEnvelope> type() {
        return TYPE;
    }
}
