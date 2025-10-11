// build.gradle.kts (root)
import java.util.Properties
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
    id("org.springframework.boot") version "3.5.6" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
    kotlin("jvm") version "1.9.25" apply false
    kotlin("plugin.spring") version "1.9.25" apply false
}

allprojects {
    group = "com.ritense.docy"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

// Shared Spring AI version - defined in agent-core and inherited by other modules
extra["springAiVersion"] = "1.0.3"

/* ---------- load .env once and inject into all subprojects ---------- */
val rootEnv: Map<String, String> = run {
    val f = file(".env")
    if (!f.exists()) emptyMap()
    else Properties().apply { f.inputStream().use { load(it) } }
        .entries.associate { it.key.toString() to it.value.toString() }
}

subprojects {
    // Pass .env vars to bootRun if the task exists in this module
    tasks.matching { it.name == "bootRun" }.configureEach {
        (this as? BootRun)?.environment(rootEnv)
    }
    // Pass .env vars to all tests, too
    tasks.withType<Test>().configureEach {
        environment(rootEnv)
    }
}
/* ------------------------------------------------------------------- */

tasks.register("runAll") {
    dependsOn(
        ":agent-core:bootRun",
        ":ui-app:bootRun",
    )
}