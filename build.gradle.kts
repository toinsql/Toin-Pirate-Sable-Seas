plugins {
    id("java-library")
    id("net.neoforged.moddev") version "2.0.141"
    id("idea")
}

val mod_id = project.findProperty("mod_id")?.toString() ?: "sableseas"
val mod_version = project.findProperty("mod_version")?.toString() ?: "1.0.0"
val mod_group_id = project.findProperty("mod_group_id")?.toString() ?: "com.toin.piratesableseas"

version = mod_version
group = mod_group_id

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

neoForge {
    version = project.findProperty("neo_version")?.toString() ?: "21.1.209"

    mods {
        create("sableseas") {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        create("client") {
            client()
            systemProperty("neoforged.enabledGameTestNamespaces", "sableseas")
        }
        create("server") {
            server()
            programArgument("--nogui")
            systemProperty("neoforged.enabledGameTestNamespaces", "sableseas")
        }
    }
}

dependencies {
    compileOnly(fileTree("run/mods") { include("*.jar") })
    compileOnly(zipTree("run/mods/create-aeronautics-bundled-1.21.1-1.3.2.jar").matching {
        include("META-INF/jarjar/*simulated*.jar")
    })
    compileOnly(zipTree("run/mods/create-1.21.1-6.0.10.jar").matching {
        include("META-INF/jarjar/*ponder*.jar")
        include("META-INF/jarjar/*flywheel*.jar")
    })

    // JUnit 5 Testing
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

sourceSets {
    test {
        val nonModJars = sourceSets.main.get().compileClasspath.filter { file ->
            !file.path.contains("run\\mods") && !file.path.contains("run/mods")
        }
        compileClasspath += nonModJars
        runtimeClasspath += nonModJars
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}
