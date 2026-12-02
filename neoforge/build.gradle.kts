import za.co.neroland.gradle.nerolandNode

// A NeoForge node (:neoforge:<mc>). Everything shared - ModDevGradle, the jar name, common/ source, Maven publishing,
// Neroland Core, Sentry JarJar, unit tests, neoforge.mods.toml tokens, runs, ecjCheck - is za.co.neroland.neoforge;
// this file holds what NeroPower does differently.
//
// 26.2 note: until NeoForge 26.2 is on the public Maven, self-build the 26.2.x branch
// (`./gradlew :neoforge:publishToMavenLocal`) and set neo_version_26.2 to the version it prints.
plugins {
    id("za.co.neroland.neoforge")
}

val node = nerolandNode
val nerotechVersion = node.prop("nerotech_version")!!

dependencies {
    // NeroTech (required): the machine framework NeroPower builds on. A mod of its own, never jar-in-jar; built per
    // Minecraft line, so the artifact is named after this exact line.
    implementation("za.co.neroland.nerotech:nerotech-neoforge-${node.mc}:$nerotechVersion")
}

// The NeroTech floor is the version this jar compiles against.
node.tokens["nerotech_version_range"] = "[$nerotechVersion,1.0)"
