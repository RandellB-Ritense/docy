plugins {
    kotlin("jvm") version "1.9.25"
    kotlin("plugin.spring") version "1.9.25"
    id("org.springframework.boot") version "3.5.6"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.flywaydb.flyway") version "10.17.0"
}

configurations {
    create("flywayMigration")
}
val springAiVersion by extra("1.0.2")

group = "com.ritense.docy"
version = "0.0.1-SNAPSHOT"
description = "agent-core"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {

    // Align all Spring AI versions via BOM
    implementation("org.springframework.ai:spring-ai-spring-boot-starter:1.0.3")
    implementation("org.springframework.ai:spring-ai-starter-model-mistral-ai:1.0.3")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // Core Spring AI autoconfig + the Mistral provider (chat + embeddings)
    implementation("org.springframework.ai:spring-ai-spring-boot-starter")

    implementation("org.flywaydb:flyway-core:10.17.0")
    implementation("org.flywaydb:flyway-database-postgresql:10.17.0")
    implementation("org.postgresql:postgresql:42.7.3")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.17.1")

    implementation("me.paulschwarz:spring-dotenv:4.0.0")

    testImplementation("org.springframework.boot:spring-boot-starter-test")

    "flywayMigration"("org.postgresql:postgresql:42.7.3")
    "flywayMigration"("org.flywaydb:flyway-database-postgresql:10.17.0")
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}
dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:$springAiVersion")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

flyway {
    url = System.getenv("SPRING_DATASOURCE_URL") ?: "jdbc:postgresql://localhost:5432/docy"
    user = "postgres"
    password = System.getenv("POSTGRES_PASSWORD") ?: "postgres"
    driver = "org.postgresql.Driver"
    schemas = arrayOf("app", "rag")
    locations = arrayOf("classpath:db/migration")
    configurations = arrayOf("flywayMigration")
}
