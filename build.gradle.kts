plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.19.7"
}

fun prop(name: String) = property(name) as String

val mcVersion = stonecutter.current.version
val javaVersion = prop("java_version").toInt()

version = "${prop("mod_version")}+$mcVersion"
group = prop("maven_group")

base {
    archivesName = prop("archives_base_name")
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${prop("loader_version")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")
}

loom {
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = "../../run"
    }
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "mod_id" to prop("mod_id"),
        "minecraft_range" to prop("minecraft_range"),
        "loader_version" to prop("loader_version"),
        "java_version" to javaVersion,
        "fabric_api_id" to prop("fabric_api_id"),
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "*.mixins.json")) {
        expand(props)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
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
