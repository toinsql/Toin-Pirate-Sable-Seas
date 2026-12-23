package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegionalSeaTest {
    @Test void weatherOnlyOverridesMatchingBiomesAndRevertsOnClear() {
        var state=new RegionalSea.State();
        var ids=new String[16];
        ids[15]="minecraft:ocean";
        ids[14]="minecraft:beach";
        state.biomes.put(-1L,ids);
        var clear=RegionalSea.parseProfile("sailing|10|90");
        var storm=RegionalSea.parseProfile("rough|22|130");
        state.update("minecraft:ocean",clear);
        state.update("minecraft:ocean@thunder",storm);
        state.refresh("rain");
        assertSame(clear,RegionalSea.lookup(state.published,-.1,-1).config);
        assertNull(RegionalSea.lookup(state.published,-5,-1));
        assertNull(RegionalSea.lookup(state.published,0,0));
        var previous=state.published;
        state.refresh("thunder");
        assertSame(storm,RegionalSea.lookup(state.published,-.1,-1).config);
        assertSame(clear,RegionalSea.lookup(previous,-.1,-1).config);
        state.refresh("clear");
        assertSame(clear,RegionalSea.lookup(state.published,-.1,-1).config);
        state.update("minecraft:ocean",null);
        state.refresh("clear");
        assertNull(state.published);
    }

    @Test void profilesKeepSailingDefaultsAndRejectInvalidWind() {
        var cfg=RegionalSea.parseProfile("sailing|13|450");
        assertEquals(13,cfg.windSpeed());
        assertEquals(90,cfg.windAngle());
        assertEquals(2,cfg.distance());
        assertEquals(2,cfg.heightScale());
        assertEquals(2,cfg.sharpnessScale());
        assertEquals(3,cfg.randomness());
        for(String invalid:new String[]{"rough|-1","rough|51","sailing|NaN","normal|10|Infinity","bad"})
            assertThrows(IllegalArgumentException.class,()->RegionalSea.parseProfile(invalid));
    }
}
