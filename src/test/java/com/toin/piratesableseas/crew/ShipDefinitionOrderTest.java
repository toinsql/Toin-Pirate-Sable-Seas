package com.toin.piratesableseas.crew;

import java.io.File;
import java.net.*;
import java.util.Arrays;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Whoever asks first may ask for any part. A client that joins a server starts at Behavior. */
class ShipDefinitionOrderTest {
    @ParameterizedTest
    @ValueSource(strings={"","$Behavior","$Handling","$Gunnery","$Model","$Hand","$Post","$Spawn","$Allegiance"})
    void everyPartLoadsFirst(String part) throws Exception {
        var path=Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(p->{
            try { return new File(p).toURI().toURL(); } catch(MalformedURLException e) { throw new IllegalStateException(e); }
        }).toArray(URL[]::new);
        try(var fresh=new URLClassLoader(path,ClassLoader.getPlatformClassLoader())) {
            Class.forName("com.toin.piratesableseas.crew.ShipDefinition"+part,true,fresh);
        }
    }
}
