plugins {
    kotlin("jvm") version "1.9.25"
    kotlin("plugin.spring") version "1.9.25"
    id("org.springframework.boot") version "3.5.6"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.ritense.docy"
version = "0.0.1-SNAPSHOT"
description = "ingest-worker"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

val springAiVersion: String by rootProject.extra

dependencies {
    // Use Spring AI BOM for version management
    implementation(platform("org.springframework.ai:spring-ai-bom:$springAiVersion"))
    
    runtimeOnly("org.postgresql:postgresql")
    implementation(project(":agent-core")) // brings Spring AI to compileClasspath

    implementation("org.springframework.boot:spring-boot-starter")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.17.1")
    implementation("org.eclipse.jgit:org.eclipse.jgit:6.10.0.202406032230-r")

    implementation("org.springframework.ai:spring-ai-starter-model-mistral-ai")
    implementation("org.springframework.ai:spring-ai-starter-model-ollama")


    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
