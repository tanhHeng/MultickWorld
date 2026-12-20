plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.19.7"
    id("com.modrinth.minotaur") version "2.10.0"
}

fun prop(name: String) = property(name) as String

val mcVersion = stonecutter.current.version
val javaVersion = prop("java_version").toInt()

val legacyPlay = stonecutter.eval(mcVersion, "<1.20.2")
val legacyResources = when {
    stonecutter.eval(mcVersion, "<1.18") -> "legacy1171"
    stonecutter.eval(mcVersion, "<1.19") -> "legacy1182"
    else -> "legacy"
}

version = "${prop("mod_version")}+$mcVersion"
group = prop("maven_group")

base {
    archivesName = prop("archives_base_name")
}

repositories {
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${prop("loader_version")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")
    if (hasProperty("carpet_modrinth")) modCompileOnly("maven.modrinth:carpet:${prop("carpet_modrinth")}")
    if (legacyPlay) modLocalRuntime("maven.modrinth:carpet:${prop("carpet_modrinth")}")
    if (hasProperty("carpet_tis_modrinth")) modCompileOnly("maven.modrinth:carpet-tis-addition:${prop("carpet_tis_modrinth")}")
}

loom {
    val resources = if (legacyPlay) legacyResources else "resources"
    accessWidenerPath = rootProject.file("src/main/$resources/${prop("mod_id")}.accesswidener")
    runConfigs.configureEach {
        ideConfigGenerated(true)
    }
}

tasks.processResources {
    if (legacyPlay) {
        val legacy = rootProject.file("src/main/$legacyResources")
        exclude { it.name.endsWith(".accesswidener") && it.file.parentFile != legacy }
        from(legacy)
    }
    val props = mapOf(
        "version" to project.version,
        "mod_id" to prop("mod_id"),
        "minecraft_range" to prop("minecraft_range"),
        "loader_version" to prop("loader_version"),
        "java_version" to javaVersion,
        "fabric_api_id" to prop("fabric_api_id"),
        "criterionProgress" to if (stonecutter.eval(mcVersion, "<1.20.2")) "\"CriterionProgressMixin\", " else "",
        "tickNextTickData" to if (stonecutter.eval(mcVersion, "<1.18")) "\"TickNextTickDataMixin\", " else "",
        "clientLanguage" to if (stonecutter.eval(mcVersion, "<1.20.2")) "\"ServerPlayerMixin\", " else "",
        "queuedDispatch" to if (stonecutter.eval(mcVersion, "<1.19")) "\"PacketUtilsMixin\", " else "",
        "worldResources" to if (stonecutter.eval(mcVersion, "<1.18")) "\"TagManagerMixin\", \"TagFactoryImplMixin\""
            else "\"ReloadableServerResourcesAccessor\", \"WorldLoaderMixin\"",
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "*.mixins.json")) {
        expand(props)
    }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "LICENSE_${prop("mod_id")}" } }
}

// Uploaded by .github/workflows/release.yml; reads MODRINTH_TOKEN and MODRINTH_CHANGELOG from the environment.
modrinth {
    val modVersion = prop("mod_version")
    projectId = "multickworld"
    versionType = when {
        "-alpha" in modVersion -> "alpha"
        "-beta" in modVersion || "-rc" in modVersion -> "beta"
        else -> "release"
    }
    uploadFile.set(tasks.remapJar)
    gameVersions.addAll(prop("game_versions").split(","))
    loaders.add("fabric")
    environment = "dedicated_server_only"
    changelog = providers.environmentVariable("MODRINTH_CHANGELOG")
    dependencies {
        required.project("fabric-api")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

// `-Pmultickworld.<key>=<value>` reaches the game run as a JVM system property (e.g. D13's idleStopSeconds in tests).
tasks.withType<JavaExec>().configureEach {
    providers.gradlePropertiesPrefixedBy("multickworld.").get().forEach(::systemProperty)
}

java {
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)
    withSourcesJar()
}

// MC 1.17–1.20.4 cannot run on the default JDK 26; run them on JDK 17.
// Register the JDK via `org.gradle.java.installations.paths` in ~/.gradle/gradle.properties.
if (javaVersion <= 17) {
    tasks.withType<JavaExec>().configureEach {
        javaLauncher = javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(17)
        }
    }
}
