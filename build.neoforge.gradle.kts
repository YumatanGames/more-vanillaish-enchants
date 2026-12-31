import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    id("net.neoforged.moddev") version "2.0.148"
}

version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = "${sc.properties["mod.id"]}-neoforge"

val modId: String = sc.properties.getOrNull("mod.neo_id") ?: sc.properties["mod.id"]

val requiredJava = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    sc.current.parsed >= "1.18" -> JavaVersion.VERSION_17
    sc.current.parsed >= "1.17" -> JavaVersion.VERSION_16
    else -> JavaVersion.VERSION_1_8
}

repositories {
    /**
     * Restricts dependency search of the given [groups] to the [maven URL][url],
     * improving the setup speed.
     */
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }
    strictMaven("https://www.cursemaven.com", "CurseForge", "curse.maven")
    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
}


neoForge {
    version = sc.properties["deps.neo_loader"]

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        register("client") {
            gameDirectory = file("../../run/")
            client()
        }

        register("server") {
            gameDirectory = file("../../run/")
            server()
        }
    }
}

// each loader compiles the shared code plus its own package. The MineColonies Enchanter only exists on 1.21.1.
sourceSets.main {
    java.exclude("**/enchants/fabric/**")
    if (sc.current.parsed >= "1.21.11") {
        java.exclude("**/EnchanterBookModifier.java", "**/heads/client/MobHead*.java", "**/AgeableModelInvoker.java", "**/LivingRendererAccessor.java")
    } else {
        java.exclude("**/heads/client/modern/**")
    }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    processResources {
        // src/versioned/<from>_to_<until> holds files that differ between Minecraft versions (recipes)
        val versioned = rootProject.file("src/versioned")
        versioned.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            val (from, until) = dir.name.split("_to_")
            if (sc.current.parsed >= from && sc.current.parsed <= until) from(dir)
        }

        fun MutableMap<String, String>.register(key: String, value: String) {
            inputs.property(key, value)
            set(key, value)
        }

        val props = buildMap {
            register("id", modId)
            register("name", sc.properties["mod.name"])
            register("version", sc.properties["mod.version"])
            register("minecraft", sc.properties["mod.mc_compat"])
        }

        filesMatching("META-INF/neoforge.mods.toml") { expand(props) }

        // the built-in datapack states its format differently per version
        val format = when {
            sc.current.parsed >= "26.4" -> "\"min_format\": 129, \"max_format\": 129"
            sc.current.parsed >= "26.3" -> "\"min_format\": 121, \"max_format\": 121"
            sc.current.parsed >= "1.21.11" -> "\"min_format\": 94, \"max_format\": 94"
            else -> "\"pack_format\": 48"
        }
        inputs.property("format", format)
        filesMatching("**/pack.mcmeta") { expand("format" to format) }

        val clientMixins = if (sc.current.parsed >= "1.21.11") "\"ModelPartAccessor\"" else
            "\"AgeableModelInvoker\", \"LivingRendererAccessor\", \"ModelPartAccessor\""
        inputs.property("clientMixins", clientMixins)

        val mixinJava = "JAVA_${requiredJava.majorVersion}"
        filesMatching("*.mixins.json") { expand("java" to mixinJava, "clientMixins" to clientMixins) }

        exclude("fabric.mod.json", "*.ct", "*.classtweaker", "more_vanillaish_enchants.fabric.mixins.json")
        if (sc.current.parsed >= "1.21.11") exclude("data/neoforge/**", "data/more_vanillaish_enchants/loot_modifiers/**")
    }

    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }

    // Includes the license file in the built mod
    withType<Jar> {
        val name = sc.properties["mod.id"]
        inputs.property("mod_id", name)
        from("../../LICENSE") { rename { "$it-$name" } }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

        inputs.property("version", sc.properties["mod.version"])
        from(jar.flatMap { it.archiveFile }, named<Jar>("sourcesJar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${sc.properties["mod.version"]}"))
    }
}
