plugins {
    id("uxm.paper-plugin")
}

group = "com.uxplima"
version = project.findProperty("projectVersion")?.toString() ?: "0.0.1-SNAPSHOT"

uxplima {
    slug = "plots"
}

repositories {
    maven("https://repo.extendedclip.com/releases/") // PlaceholderAPI
}

dependencies {
    implementation(uxm.uxmlib.common)
    implementation(uxm.uxmlib.command)
    implementation(uxm.uxmlib.item)
    implementation(uxm.uxmlib.gui)
    implementation(uxm.uxmlib.menu)
    implementation(uxm.uxmlib.storage)
    implementation(uxm.uxmlib.condition)
    implementation(uxm.uxmlib.integration)
    implementation(uxm.uxmlib.packet)
    implementation(uxm.uxmlib.hud)
    implementation(uxm.uxmlib.bedrock)
    implementation(uxm.uxmlib.redis)
    implementation(uxm.uxmlib.schematic)
    implementation(uxm.configurate.hocon)
    implementation(uxm.bstats.bukkit)
    compileOnly(uxm.placeholderapi)
    compileOnly(libs.lettuce.core)
}

// joml ships class files whose attributes javac warns about.
tasks.withType<JavaCompile>().configureEach { options.compilerArgs.add("-Xlint:-classfile") }
