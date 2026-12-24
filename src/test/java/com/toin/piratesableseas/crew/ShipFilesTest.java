package com.toin.piratesableseas.crew;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The files other mods will copy from must stay correct. */
class ShipFilesTest {
    private static final Path RESOURCES=Path.of("src/main/resources"),CODE=Path.of("src/main/java/com/toin/piratesableseas");
    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file,StandardCharsets.UTF_8)).getAsJsonObject();
    }
    @Test void shipsPointToThingsThatExist() throws IOException {
        var pt=read(RESOURCES.resolve("assets/sableseas/lang/pt_br.json"));
        var en=read(RESOURCES.resolve("assets/sableseas/lang/en_us.json"));
        var roles=Set.of("captain","helmsman","gunner","sailor","lookout","marine");
        int count=0;
        try(var files=Files.list(RESOURCES.resolve("data/sableseas/sableseas_ships"))) {
            for(var file:files.toList()) {
                count++;
                var ship=read(file);
                var structure=ship.getAsJsonObject("model").get("structure").getAsString().split(":");
                assertTrue(Files.exists(RESOURCES.resolve("data/"+structure[0]+"/structure/"+structure[1]+".nbt")),file+" has no structure");
                var name=ship.getAsJsonObject("name").get("translate").getAsString();
                assertTrue(pt.has(name) && en.has(name),"no name for "+file);
                var aboard=new ArrayList<String>();
                for(var hand:ship.getAsJsonArray("crew")) aboard.add(hand.getAsJsonObject().get("role").getAsString());
                assertTrue(roles.containsAll(aboard),"roles "+aboard);
                // One pair of hands is enough where the binnacle keeps the course.
                assertTrue(aboard.contains("captain") && (aboard.contains("helmsman") || aboard.stream().noneMatch(List.of("gunner","sailor","marine")::contains)),file+" cannot sail");
                if(ship.has("gunnery")) assertTrue(aboard.containsAll(List.of("gunner","sailor")),file+" cannot fight");
            }
        }
        assertTrue(count>=3);
    }
    @Test void everyChestHasItsLoot() throws IOException {
        var name=Pattern.compile("sableseas:chests/[a-z_]+");
        int found=0;
        try(var files=Files.walk(RESOURCES.resolve("data/sableseas"))) {
            for(var file:files.filter(f->f.toString().endsWith(".nbt") || f.toString().contains("sableseas_ships")).filter(Files::isRegularFile).toList()) {
                var raw=Files.readAllBytes(file);
                if(raw.length>2 && raw[0]==0x1f) try(var in=new java.util.zip.GZIPInputStream(new ByteArrayInputStream(raw))) { raw=in.readAllBytes(); }
                var uses=name.matcher(new String(raw,StandardCharsets.ISO_8859_1));
                while(uses.find()) {
                    found++;
                    assertTrue(Files.exists(RESOURCES.resolve("data/sableseas/loot_table/"+uses.group().substring(10)+".json")),file+" "+uses.group());
                }
            }
        }
        assertTrue(found>20,"found "+found);
    }
    @Test void everyOrderHasWords() throws IOException {
        var pt=read(RESOURCES.resolve("assets/sableseas/lang/pt_br.json"));
        var en=read(RESOURCES.resolve("assets/sableseas/lang/en_us.json"));
        var shout=Pattern.compile("shout\\(([^;]*)\\);");
        var word=Pattern.compile("\"([a-z_]+)\"");
        int found=0;
        for(var name:List.of("crew/Captain.java","crew/Station.java","crew/Housekeeping.java","crew/CrewShip.java","crew/CrewFleet.java","crew/Thieves.java","crew/Fishery.java","crew/Medics.java","crew/Minstrels.java",
                "crew/Guide.java","crew/FireShip.java","crew/MonsterHunt.java","crew/Patrol.java","crew/Spur.java","crew/Boarders.java","crew/Divers.java","crew/Salvage.java","crew/Regatta.java")) {
            var calls=shout.matcher(Files.readString(CODE.resolve(name),StandardCharsets.UTF_8));
            while(calls.find()) {
                var words=word.matcher(calls.group(1));
                while(words.find()) {
                    found++;
                    var key="message.sableseas.crew.order."+words.group(1);
                    assertTrue(pt.has(key) && en.has(key),key);
                }
            }
        }
        assertTrue(found>8,"found "+found);
    }
    @Test void aReloadAlwaysEndsWithALoadedGun() {
        int phase=CannonDrill.EMPTY,ticks=0;
        for(int i=0;i<12 && phase!=CannonDrill.READY;i++) {
            phase=CannonDrill.after(phase);
            if(phase!=CannonDrill.READY) ticks+=CannonDrill.length(phase,180);
        }
        assertEquals(CannonDrill.READY,phase);
        assertEquals(2,CannonDrill.charge(phase));
        assertTrue(ticks>140 && ticks<=185,"took "+ticks);
        assertEquals(0,CannonDrill.recoil(CannonDrill.RUN_OUT,36,36,1),1e-6);
    }
}
