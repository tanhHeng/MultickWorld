plugins {
    id("dev.kikugie.stonecutter")
}
stonecutter active "1.21.11"

val modVersion = property("mod_version") as String

// `./gradlew collectJars` builds every version and gathers the release jars in build/release/.
tasks.register<Sync>("collectJars") {
    group = "build"
    dependsOn(subprojects.map { "${it.path}:remapJar" })
    subprojects.forEach { from(it.layout.buildDirectory.dir("libs")) }
    include("*-$modVersion+*.jar")
    exclude("*-sources.jar")
    into(layout.buildDirectory.dir("release"))
}

// `./gradlew publishModrinth` uploads every version's jar to Modrinth.
tasks.register("publishModrinth") {
    group = "publishing"
    dependsOn(subprojects.map { "${it.path}:modrinth" })
}
