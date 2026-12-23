plugins {
    id("java-library")
    id("net.neoforged.moddev") version "2.0.141"
    id("idea")
}

val mod_id = project.findProperty("mod_id")?.toString() ?: "sableseas"
val mod_version = providers.gradleProperty("mod_version").get()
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
        val serverDir = layout.projectDirectory.dir("run/multiplayer/server")
        val prepareLocalServer = tasks.register<Copy>("prepareAnchorTestServer") {
            from("run/mods") { into("mods") }
            from("run/config") { into("config") }
            into(serverDir)
            doLast {
                val properties = serverDir.file("server.properties").asFile
                if (!properties.exists()) {
                    properties.writeText("server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\n")
                }
            }
        }

        create("client") {
            client()
            systemProperty("neoforged.enabledGameTestNamespaces", "sableseas")
        }
        create("server") {
            server()
            gameDirectory.set(serverDir)
            programArgument("--nogui")
            systemProperty("neoforged.enabledGameTestNamespaces", "sableseas")
            taskBefore(prepareLocalServer)
        }

        listOf(
            "client2" to "AnchorTester2",
            "client3" to "AnchorTester3",
            "client4" to "AnchorTester4"
        ).forEach { (runName, username) ->
            val gameDir = layout.projectDirectory.dir("run/multiplayer/$runName")
            val prepareRun = tasks.register<Copy>("prepare${runName.replaceFirstChar(Char::uppercase)}") {
                from("run/mods") { into("mods") }
                from("run/config") { into("config") }
                into(gameDir)
            }

            create(runName) {
                client()
                gameDirectory.set(gameDir)
                programArgument("--username")
                programArgument(username)
                programArgument("--server")
                programArgument("127.0.0.1")
                programArgument("--port")
                programArgument("25565")
                systemProperty("neoforged.enabledGameTestNamespaces", "sableseas")
                taskBefore(prepareRun)
            }
        }
    }
}

dependencies {
    compileOnly(fileTree("run/mods") { include("*.jar") })
    compileOnly(zipTree("run/mods/sable-neoforge-1.21.1-2.0.5.jar").matching {
        include("META-INF/jarjar/*sable_rapier*.jar")
    })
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

tasks.processResources {
    inputs.property("mod_version", mod_version)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand("mod_version" to mod_version)
    }
}

tasks.test {
    useJUnitPlatform()
}
