package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.network.FoamConfigSyncPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FoamSettingsAppearanceTest {
    @Test
    void appearanceCommandsPreserveAndSynchronizeTheirValues() {
        FoamSettings settings = FoamSettings.DEFAULT.with("opacity", 6.0).with("brightness", 3.0);
        assertEquals(6.0, settings.opacity());
        assertEquals(3.0, settings.brightness());
        assertEquals(8.0, settings.with("opacity", 99).opacity());
        assertEquals(4.0, settings.with("brightness", 99).brightness());
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new FoamConfigSyncPayload(settings).write(buf);
            assertEquals(settings, new FoamConfigSyncPayload(buf).settings());
        } finally {
            buf.release();
        }
    }
}
