import java.util.zip.ZipFile

plugins {
    idea
    `maven-publish`
    jacoco
    id("net.minecraftforge.gradle") version "6.0.54"
    id("org.parchmentmc.librarian.forgegradle") version "1.2.0"
    id("org.spongepowered.mixin") version "0.7.38"
}

group = "com.goodcontent"
version = property("mod_version") as String
base {
    archivesName.set(property("artifact_name") as String)
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(17))
}

minecraft {
    mappings("official", property("minecraft_version") as String)
    copyIdeResources = true
    jarJar.enable()

    runs {
        configureEach {
            workingDirectory(project.file("run"))
            property("forge.logging.console.level", "debug")
            property("mixin.env.remapRefMap", "true")
            property("mixin.env.refMapRemappingFile", "${projectDir}/build/createSrgToMcp/output.srg")
            mods {
                create(property("mod_id") as String) {
                    source(sourceSets.main.get())
                }
            }
        }
        create("client")
        create("server") { arg("--nogui") }
        create("gameTestServer") {
            workingDirectory(project.file("run-gametest"))
            property("forge.enableGameTest", "true")
            property("forge.gameTestServer", "true")
            property("forge.enabledGameTestNamespaces", property("mod_id") as String)
            arg("--nogui")
        }
    }
}

repositories {
    maven("https://maven.minecraftforge.net")
    maven("https://harleyoconnor.com/maven")
    maven("https://repo.spongepowered.org/repository/maven-public/")
    maven("https://maven.llamalad7.mixinextras.org/releases/")
    maven("https://maven.valkyrienskies.org") { content { includeGroup("org.valkyrienskies.core") } }
    maven("https://www.cursemaven.com") { content { includeGroup("curse.maven") } }
    mavenCentral()
}

val nativeDietProbe by configurations.creating

dependencies {
    minecraft("net.minecraftforge:forge:${property("minecraft_version")}-${property("forge_version")}")
    nativeDietProbe("curse.maven:diet-443570:4813904") { isTransitive = false }
    // Only a compile boundary: HUD is still optional at runtime and core never
    // compiles against HUD implementation. Rebuild core first for source changes.
    val physiologyClasses = providers.gradleProperty("physiologyCompileClasses").orNull
        ?: "../diet-nutrition-and-metabolism/build/classes/java/main"
    check(file(physiologyClasses).resolve("com/goodcontent/nutritionandmetabolism/client/ClientMetabolicState.class").isFile) {
        "Compile Physiology first or bind -PphysiologyCompileClasses=/absolute/classes/path"
    }
    compileOnly(files(physiologyClasses))
    testCompileOnly(files(physiologyClasses))
    testRuntimeOnly(files(physiologyClasses)) // HUD presentation tests consume the source-owned snapshot
    compileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    testCompileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    testRuntimeOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    compileOnly(fg.deobf("curse.maven:hyle-609850:7736352"))
    compileOnly(fg.deobf("curse.maven:thirst-was-taken-679270:6660408"))
    compileOnly(fg.deobf("curse.maven:cold-sweat-506194:9391559"))
    compileOnly(fg.deobf("curse.maven:pollution-of-the-realms-269973:9919400"))
    compileOnly(fg.deobf("curse.maven:little-logistics-570050:4799459"))
    compileOnly(fg.deobf("curse.maven:weather-storms-tornadoes-237746:5244118"))
    compileOnly(fg.deobf("curse.maven:creativecore-257814:7649757"))
    compileOnly(fg.deobf("curse.maven:ambientsounds-254284:7550220"))
    compileOnly(fg.deobf("curse.maven:oculus-581495:6020952"))
    compileOnly(fg.deobf("curse.maven:sophisticated-core-618298:10158083"))
    compileOnly(fg.deobf("curse.maven:sophisticated-storage-619320:10219308"))
    compileOnly(fg.deobf("curse.maven:curios-api-309927:6418456"))
    compileOnly(fg.deobf("curse.maven:mantle-74924:9446748"))
    compileOnly(fg.deobf("curse.maven:tinkers-construct-74072:8944121"))
    compileOnly(fg.deobf("curse.maven:polymorph-388800:6450982"))
    compileOnly(fg.deobf("curse.maven:architectury-api-419699:5137938"))
    compileOnly(fg.deobf("curse.maven:epic-fight-mod-405076:10509594"))
    compileOnly(fg.deobf("curse.maven:valkyrien-skies-258371:7906689"))
    compileOnly(fg.deobf("curse.maven:realistic-block-physics-375616:6393411"))
    compileOnly(fg.deobf("curse.maven:realistic-physics-1030082:6026115"))
    compileOnly(fg.deobf("curse.maven:rehooked-1096531:6341096"))
    testRuntimeOnly(fg.deobf("curse.maven:rehooked-1096531:6341096"))
    compileOnly(fg.deobf("curse.maven:patchouli-306770:7731017"))
    compileOnly("org.valkyrienskies.core:api:1.1.0+cf208d8b56")
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testImplementation("com.google.code.gson:gson:2.10.1")
}

tasks.named<Jar>("jar") {
    dependsOn(tasks.named("compileJava"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(layout.buildDirectory.file("tmp/compileJava/compileJava-refmap.json")) {
        rename { "auto_fading_survival_hud.refmap.json" }
    }
    finalizedBy("reobfJar")
}

val stageRuntimeJar by tasks.registering(Copy::class) {
    group = "build"
    description = "Stages the reobfuscated runtime jar into build/libs using the canonical release filename."
    dependsOn(tasks.named("reobfJar"))
    mustRunAfter(tasks.named("jarJar"))
    mustRunAfter(tasks.named("reobfJarJar"))
    from(layout.buildDirectory.file("reobfJar/output.jar"))
    into(layout.buildDirectory.dir("libs"))
    rename { "${base.archivesName.get()}-$version.jar" }
}

tasks.named("assemble") {
    dependsOn(stageRuntimeJar)
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

tasks.named<JavaCompile>("compileJava") {
    val refmap = layout.buildDirectory.file("tmp/compileJava/compileJava-refmap.json")
    outputs.file(refmap)
    // A rerun with no changed Java sources must still run the Mixin processor.
    options.isIncremental = false
    doLast { check(refmap.get().asFile.isFile) { "Production Mixin refmap was not generated" } }
}

tasks.test {
    useJUnitPlatform()
    systemProperty("salience.nativeDiet", nativeDietProbe.singleFile.absolutePath)
    finalizedBy(tasks.jacocoTestReport)
}

tasks.register("verifyFast") {
    group = "verification"
    description = "Runs deterministic unit/resource checks without Forge game tests."
    dependsOn(tasks.named("check"))
}

tasks.register("verifyFull") {
    group = "verification"
    description = "Runs deterministic checks and verifies the reobfuscated runtime JAR; rendering requires manual client review."
    dependsOn(tasks.named("verifyFast"))
    dependsOn("verifyRuntimeJar")
}

val verifyRuntimeJar by tasks.registering {
    group = "verification"
    description = "Rejects a runtime JAR with a missing or incomplete production mixin refmap."
    dependsOn(stageRuntimeJar)

    val runtimeJar = layout.buildDirectory.file("libs/${base.archivesName.get()}-$version.jar")
    inputs.file(runtimeJar)

    doLast {
        ZipFile(runtimeJar.get().asFile).use { zip ->
            val refmap = zip.getEntry("auto_fading_survival_hud.refmap.json")
                ?: throw GradleException("Runtime JAR is missing auto_fading_survival_hud.refmap.json")
            val refmapText = zip.getInputStream(refmap).bufferedReader().use { it.readText() }
            check(refmapText.contains("GuiMixin") && refmapText.contains("renderHotbar") && refmapText.contains("renderSlot")) {
                "Runtime refmap lacks the production mappings for GuiMixin"
            }
        }
    }
}

val resetGameTestMods = tasks.register<Delete>("resetGameTestMods") {
    delete(layout.projectDirectory.dir("run-gametest/mods"))
    delete(layout.projectDirectory.dir("run-gametest/world"))
}

val syncGameTestStructures = tasks.register<Sync>("syncGameTestStructures") {
    from(layout.projectDirectory.dir("src/main/resources/gameteststructures"))
    into(layout.projectDirectory.dir("run-gametest/gameteststructures"))
}

tasks.matching { it.name.startsWith("prepareRunGameTestServer") }.configureEach {
    dependsOn(resetGameTestMods)
    dependsOn(syncGameTestStructures)
}

tasks.processResources {
    val props = mapOf(
        "minecraft_version" to project.property("minecraft_version"),
        "forge_version" to project.property("forge_version"),
        "mod_id" to project.property("mod_id"),
        "mod_name" to project.property("mod_name"),
        "mod_version" to project.property("mod_version")
    )
    inputs.properties(props)
    filesMatching(listOf("META-INF/mods.toml", "pack.mcmeta")) {
        expand(props)
    }
}

mixin {
    add(sourceSets.main.get(), "auto_fading_survival_hud.refmap.json")
    config("auto_fading_survival_hud.mixins.json")
}
