package com.toin.piratesableseas.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CapstanControlPayloadTest {
    @Test
    void preservesSublevelPositionAndViewAcrossNetworkEncoding() {
        var original = new CapstanControlPayload(true, true, 125003.25, 72.5, -90005.75, 135.0F, 10.0F);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CapstanControlPayload.STREAM_CODEC.encode(buffer, original);
            assertEquals(original, CapstanControlPayload.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void preservesReleaseMessageAcrossNetworkEncoding() {
        var original = new CapstanControlPayload(false);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CapstanControlPayload.STREAM_CODEC.encode(buffer, original);
            assertEquals(original, CapstanControlPayload.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
