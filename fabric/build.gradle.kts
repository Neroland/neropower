import za.co.neroland.gradle.nerolandNode

// A Fabric node (:fabric:<mc>). Everything shared - Loom (remap on obfuscated lines), the jar name, common/ source,
// Maven publishing, Neroland Core, Fabric API, Sentry, unit tests, fabric.mod.json tokens, the access widener, runs,
// ecjCheck - is za.co.neroland.fabric; this file holds what NeroPower does differently.
plugins {
    id("za.co.neroland.fabric")
}

val node = nerolandNode
val nerotechVersion = node.prop("nerotech_version")!!

dependencies {
    // NeroTech (required): the machine framework NeroPower builds on. Built per Minecraft line; on obfuscated lines
    // the jar is intermediary-named, so Loom remaps it (modImplementation).
    add(if (node.obfuscated) "modImplementation" else "implementation", "za.co.neroland.nerotech:nerotech-fabric-${node.mc}:$nerotechVersion")
}

// The NeroTech floor is the version this jar compiles against.
node.tokens["nerotech_version"] = nerotechVersion
