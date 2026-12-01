import dev.kikugie.stonecutter.build.StonecutterBuildExtension
import net.minecraftforge.gradle.ForgeGradleExtension
import net.minecraftforge.gradle.MinecraftExtensionForProject
import net.minecraftforge.gradle.SlimeLauncherOptions
import net.minecraftforge.jarjar.gradle.JarJarExtension
import net.minecraftforge.renamer.gradle.RenamerExtension

// forge: full MinecraftForge userdev via ForgeGradle 7. Shares the common module's
// source directly (single copy -> no drift).

plugins {
    id("net.minecraftforge.gradle")
    id("net.minecraftforge.jarjar")
    id("net.minecraftforge.renamer") apply false
    id("eclipse")
    id("maven-publish")
}

val stonecutter = extensions.getByType<StonecutterBuildExtension>()
val minecraft = extensions.getByType<MinecraftExtensionForProject>()
val fg = extensions.getByType<ForgeGradleExtension>()
fun rootProp(name: String): String = rootProject.property(name).toString()
fun prop(name: String): String? = findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }

// MC version comes from the Stonecutter node (e.g. :forge:26.1.2), not a global property.
val mc: String = stonecutter.current.version
val preComponents = stonecutter.eval(mc, "<1.20.5")
if (preComponents) {
    apply(plugin = "net.minecraftforge.renamer")
}
// Minecraft range: 1.21.x cells are bounded to their API line (gradle.properties); 26.x keep [mc,).
val mcCeiling = prop("mc_ceiling_$mc")
val mcFloor = prop("mc_floor_$mc") ?: mc
val forgeVersion = prop("forge_version_$mc")
        ?: throw GradleException("Missing forge_version_$mc in gradle.properties")
val jeiVersion = prop("jei_version_$mc")
val emiFile = prop("emi_file_neoforge_$mc")
val nerolandcoreVersion = rootProp("nerolandcore_version")
val nerotechVersion = rootProp("nerotech_version")

// This node's projectDir is <loader>/versions/<v>; the authoritative loader source +
// templates live in the BRANCH root (forge/). Resolve branch-root paths via the parent.
val branchDir = project.parent!!.projectDir
val forgeBuild = forgeVersion.split("-", limit = 2)[1]
val forgeMajor = forgeBuild.split('.')[0]

// Distinct, descriptive jar name per cell.
base { archivesName = "neropower-forge-$mc" }

// Publish this cell's jar as a Maven artifact so other Nero mods can declare NeroPower a dependency:
// `za.co.neroland.neropower:neropower-forge-<mc>:<version>`. Mirrors Neroland Core's publishing setup.
// `./gradlew publishToMavenLocal` installs all nine cells locally for dev. Dependency-free POM on purpose.
publishing {
    publications {
        register<MavenPublication>("mod") {
            groupId = rootProp("mod_group_id")
            artifactId = "neropower-forge-$mc"
            version = rootProp("mod_version")
            artifact(tasks.named("jar"))
        }
    }
    // Remote target so a fresh CI runner / clone (empty ~/.m2) can resolve NeroPower — GitHub Packages
    // Maven for the NeroPower repo. `publishToMavenLocal` still works for local dev; `publish` (or
    // publishModPublicationToGitHubPackagesRepository) pushes here. Auth: gradle props gpr.user/gpr.key,
    // else env GITHUB_ACTOR/GITHUB_TOKEN (both present in GitHub Actions). Lazy getOrNull() means a
    // build that doesn't touch this repo (e.g. a contributor with no token) won't fail at configuration.
    // Privacy (POPIA/GDPR): publishes only build artifacts + version strings, no personal data.
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/Neroland/neropower")
            credentials {
                username = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                password = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
            }
        }
    }
}

// Enable Forge's Jar-in-Jar task for the embedded Sentry SDK (telemetry/NeroPowerTelemetry), mirroring
// Fabric `include` and NeoForge JarJar. The distributable is the jarJar output (`*-all.jar`).
extensions.getByType<JarJarExtension>().register()

// Pull in the shared common source + resources.
sourceSets.main.get().java.srcDir(rootProject.extra["commonJava"]!!)
sourceSets.main.get().resources.srcDir(rootProject.extra["commonResources"]!!)

// Plain-JVM unit tests (JUnit 5, no game bootstrap) — the same shared tests the neoforge nodes run,
// so a regression is caught on every loader instead of only one. They live in common/src/test/java
// (mirroring Core's layout) but `common` is not a Gradle project (see settings.gradle.kts), so each
// loader node wires the source dir itself.
// ForgeGradle has no equivalent of ModDevGradle's `addModdingDependenciesTo`, so the test source set
// simply inherits main's resolved classpath (de-obfuscated Minecraft + Forge + Core + NeroTech).
// Run with `gradlew :forge:<mc>:test`; `build`/`check` runs them automatically.
sourceSets.test.get().java.srcDir("${rootProject.projectDir}/common/src/test/java")
configurations["testCompileClasspath"].extendsFrom(configurations["compileClasspath"])
configurations["testRuntimeClasspath"].extendsFrom(configurations["runtimeClasspath"])

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

// Forge 26's ModLauncher builds a JPMS layer from the dev runtime classpath. If classes and
// processed resources are separate entries, the mod's classes can be seen as module "main" while
// mods.toml names the resources entry "neropower", producing split-package startup failures.
sourceSets.main.get().output.setResourcesDir(sourceSets.main.get().java.classesDirectory.get().asFile)

@Suppress("UNCHECKED_CAST")
val forgeRuns = minecraft.runs as NamedDomainObjectContainer<SlimeLauncherOptions>
forgeRuns.configureEach {
    workingDir.set(layout.projectDirectory.dir("runs/client"))
    systemProperty("eventbus.api.strictRuntimeChecks", "true")
    systemProperty("forge.enabledGameTestNamespaces", rootProp("mod_id"))

    if (project.hasProperty("neropowerDebug")) {
        jvmArgs("-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:5005")
    }
}

forgeRuns.register("client")

forgeRuns.register("server") {
    workingDir.set(layout.projectDirectory.dir("runs/server"))
    args("--nogui")
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
    mavenCentral()
    maven { name = "BlameJared"; url = uri("https://maven.blamejared.com/") }
}

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:$forgeVersion"))
    // EventBus 7's compile-time validator; Forge before 1.21.6 ships EventBus 6, which it cannot validate.
    if (stonecutter.eval(mc, ">=1.21.6")) {
        annotationProcessor("net.minecraftforge:eventbus-validator:7.0.6")
    }

    // Neroland Core — REQUIRED shared foundation (machine/energy framework, config, link, data
    // erasure). Compile + dev-runtime classpath; NOT jar-in-jar — Core ships as its own mod and loads
    // BEFORE NeroPower (see mods.toml dependency). Resolved from mavenLocal() / GitHub Packages
    // (nerolandcore-forge-<mc>).
    implementation("za.co.neroland.nerolandcore:nerolandcore-forge-$mc:$nerolandcoreVersion")

    // NeroTech — REQUIRED machine framework NeroPower is an add-on to (public api/ package, machine
    // base classes, thermal model). Same posture as Core: compile + dev-runtime, never bundled; loads
    // BEFORE NeroPower (mods.toml ordering AFTER). Resolved from mavenLocal() / GitHub Packages
    // (nerotech-forge-<mc>).
    implementation("za.co.neroland.nerotech:nerotech-forge-$mc:$nerotechVersion")

    // Sentry SDK (telemetry/NeroPowerTelemetry): compile against it + embed it in the jarJar output.
    implementation("io.sentry:sentry:8.64.0")
    "jarJar"("io.sentry:sentry:8.45.0")

    // JEI common API only; Forge 26.x loader artifacts are not yet published on the pinned JEI lines.
    if (jeiVersion != null) {
        compileOnly("mezz.jei:jei-$mc-common-api:$jeiVersion")
    }

    // EMI: compile-only, so any shared compat/emi plugin compiles in the Forge cells. The port publishes no
    // Forge build, so this borrows the NeoForge jar for its loader-agnostic dev.emi.emi.api classes; nothing
    // EMI-related is loaded on Forge.
    if (emiFile != null) {
        compileOnly("curse.maven:emi-unofficial-port-unstable-1544558:$emiFile")
    }
}

// Expand mods.toml from src/main/templates into generated resources.
if (preComponents) {
    val renamer = extensions.getByType<RenamerExtension>()
    renamer.mappings.from(minecraft.dependency.toSrgFile)
    val bundled = tasks.named<Jar>("jarJar") {
        archiveClassifier.set("dev-all")
    }
    renamer.classes("renameReleaseJar", bundled) {
        archiveClassifier.set("all")
    }
    tasks.named("assemble") { dependsOn("renameReleaseJar") }
}


val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val props = mapOf(
        "mod_id" to rootProp("mod_id"),
        "mod_version" to rootProp("mod_version"),
        "mod_name" to rootProp("mod_name"),
        "mod_authors" to rootProp("mod_authors"),
        "mod_license" to rootProp("mod_license"),
        "forge_loader_version_range" to "[$forgeMajor,)",
        "minecraft_version_range" to (if (mcCeiling != null) "[$mcFloor,$mcCeiling)" else "[$mc,)"),
        // Floor the required Core / NeroTech versions at what we compile against so Forge refuses to
        // load against a dependency too old to have the APIs referenced, instead of crashing at
        // registration. Never hardcode these ranges.
        "nerolandcore_version_range" to "[$nerolandcoreVersion,2.0)",
        "nerotech_version_range" to "[$nerotechVersion,1.0)",
    )
    inputs.properties(props)
    expand(props)
    from("$branchDir/src/main/templates")
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}
sourceSets.main.get().resources.srcDir(generateModMetadata)

// Pre-create run directories so VS Code debug-terminal cwd exists before first launch.
val createForgeRunDirs = tasks.register("createForgeRunDirs") {
    description = "Pre-create Forge run directories so the IDE debug-terminal cwd exists before first launch."
    doLast {
        file("runs/client").mkdirs()
        file("runs/server").mkdirs()
    }
}
tasks.matching { it.name == "configureLaunch" }.configureEach { dependsOn(createForgeRunDirs) }

// ecjCheck: run the Eclipse compiler over common + forge main sources, with the same prefs as VS Code.
val ecj by configurations.creating
dependencies {
    ecj("org.eclipse.jdt:ecj:+")
}
tasks.register<JavaExec>("ecjCheck") {
    group = "verification"
    description = "Run the Eclipse (IDE) analyzer over common + forge main sources and report its diagnostics."
    notCompatibleWithConfigurationCache("assembles the analysis classpath at execution time")
    dependsOn(tasks.named("compileJava"))
    classpath = ecj
    mainClass = "org.eclipse.jdt.internal.compiler.batch.Main"
    val exec = this
    doFirst {
        val main = sourceSets.main.get()
        val analysisCp = (main.compileClasspath.files + main.output.files)
                .filter { it.exists() }
                .joinToString(File.pathSeparator)
        val srcDirs = main.java.srcDirs.filter { it.exists() }.map { it.absolutePath }
        exec.args = listOf(
                "--release", "${project.extra["javaRelease"]}",
                "-proc:none",
                "-d", "none",
                "-properties", rootProject.file("tools/ecj.prefs").absolutePath,
                // No '-warn:' override — tools/ecj.prefs is the single source of truth for severities.
                // A CLI -warn:+token forces a category ON regardless of the prefs `ignore`, so the
                // framework-interop nullness categories would re-appear. nullanalysis=enabled in the
                // prefs already turns annotation-based analysis on for the genuine categories.
                "-annotationpath", "CLASSPATH",
                "-classpath", analysisCp,
        ) + srcDirs
    }
}
