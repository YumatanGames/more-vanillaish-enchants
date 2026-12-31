plugins {
    // This plugin applies the correct loom variant based on the Minecraft version
    id("dev.kikugie.loom-back-compat")
}

// DO NOT set group = ...!
version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = "${sc.properties["mod.id"]}-fabric"

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    sc.current.parsed >= "1.18" -> JavaVersion.VERSION_17
    sc.current.parsed >= "1.17" -> JavaVersion.VERSION_16
    else -> JavaVersion.VERSION_1_8
}

// This can be used for publishing on Modrinth and Curseforge
val compatibleVersions: List<String> = sc.properties.rawOrNull("mod", "mc_releases")
    ?.asList().orEmpty().map { it.toString() }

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

dependencies {
    /**
     * Fetches only the required Fabric API modules to not waste time downloading all of them for each version.
     * @see <a href="https://github.com/FabricMC/fabric">List of Fabric API modules</a>
     */
    fun fapi(vararg modules: String) {
        for (it in modules) modImplementation(fabricApi.module(it, sc.properties["deps.fabric_api"]))
    }

    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Applies Mojang Mappings on obfuscated versions
    loomx.applyMojangMappings()

    // Use `mod{dependency type}` even on 26.1+ - loom-back-compat converts them
    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")

}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json") // Useful for interface injection
    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
    }

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run") // Shares the run directory between versions
        jvmArguments.add("-Dmixin.debug.export=true") // Exports transformed classes for debugging
    }
}

// each loader compiles the shared code plus its own package
sourceSets.main {
    java.exclude("**/enchants/neoforge/**")
    if (sc.current.parsed >= "1.21.11") java.exclude("**/heads/client/MobHead*.java", "**/AgeableModelInvoker.java", "**/LivingRendererAccessor.java")
    else java.exclude("**/heads/client/modern/**")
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
            register("id", sc.properties["mod.id"])
            register("name", sc.properties["mod.name"])
            register("version", sc.properties["mod.version"])
            register("minecraft", sc.properties["mod.mc_compat"])
            register("loader", Regex("\\d+\\.\\d+").find(sc.properties["deps.fabric_loader"])!!.value)
        }

        filesMatching("fabric.mod.json") { expand(props) }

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
        val fabricClientMixins = if (sc.current.parsed >= "1.21.11" && sc.current.parsed < "26.4") "\"SpecialRenderersAccessor\"" else ""
        inputs.property("fabricClientMixins", fabricClientMixins)

        val mixinJava = "JAVA_${requiredJava.majorVersion}"
        filesMatching("*.mixins.json") { expand("java" to mixinJava, "clientMixins" to clientMixins, "fabricClientMixins" to fabricClientMixins) }

        exclude("META-INF/neoforge.mods.toml")
        exclude("data/neoforge/**", "datapacks/**", "data/more_vanillaish_enchants/loot_modifiers/**")
        from(rootProject.file("src/main/resources/datapacks")) { into("resourcepacks") }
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
        // loomx.mod(Sources)Jar returns the jar task for the applied loom variant
        from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${sc.properties["mod.version"]}"))
    }
}
