import za.co.neroland.gradle.nerolandNode

// A MinecraftForge node (:forge:<mc>). Everything shared - ForgeGradle, JarJar, the legacy renamer, common/ source,
// Maven publishing, Neroland Core, Sentry, unit tests, mods.toml tokens, runs, ecjCheck - is za.co.neroland.forge;
// this file holds what NeroPower does differently.
plugins {
    id("za.co.neroland.forge")
}

val node = nerolandNode
val nerotechVersion = node.prop("nerotech_version")!!

dependencies {
    // NeroTech (required): the machine framework NeroPower builds on. Built per Minecraft line.
    implementation("za.co.neroland.nerotech:nerotech-forge-${node.mc}:$nerotechVersion")
}

// The NeroTech floor is the version this jar compiles against.
node.tokens["nerotech_version_range"] = "[$nerotechVersion,1.0)"
