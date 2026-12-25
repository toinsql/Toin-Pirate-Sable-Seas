plugins {
    id("java-library")
    id("net.neoforged.moddev") version "2.0.141"
}

val sea = file(providers.gradleProperty("sable_seas").get())
val modVersion = providers.gradleProperty("mod_version").get()

version = modVersion
group = "com.toin.calmaria"
base { archivesName = "calmaria" }

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

neoForge {
    version = providers.gradleProperty("neo_version").get()
    mods { create("calmaria") { sourceSet(sourceSets.main.get()) } }
}

dependencies {
    // Nada disto entra no jar: o Sable, o Create e o Sable Seas são instalados à parte.
    compileOnly(fileTree(sea.resolve("run/mods")) { include("*.jar") })
    compileOnly(zipTree(sea.resolve("run/mods/sable-neoforge-1.21.1-2.0.5.jar")).matching { include("META-INF/jarjar/*.jar") })
    compileOnly(zipTree(sea.resolve("run/mods/create-aeronautics-bundled-1.21.1-1.3.2.jar")).matching { include("META-INF/jarjar/*simulated*.jar") })
    compileOnly(files(sea.resolve("build/classes/java/main")))
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

tasks.processResources {
    inputs.property("version", modVersion)
    filesMatching("META-INF/neoforge.mods.toml") { expand("version" to modVersion) }
}

tasks.jar { from("LICENSE") }
