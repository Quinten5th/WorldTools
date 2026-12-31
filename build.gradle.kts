plugins {
    kotlin("jvm") version "2.5.0" apply false
    id("net.fabricmc.fabric-loom") version "1.20-SNAPSHOT" apply false
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "maven-publish")
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "net.fabricmc.fabric-loom")

    extensions.configure<BasePluginExtension> { archivesName.set(project.properties["archives_base_name"]!! as String) }
    group = project.properties["maven_group"]!!
    version = "${project.properties["mod_version"]!!}+${project.properties["minecraft_version"]!!}"

    repositories {
        maven("https://maven.shedaniel.me/")
        maven("https://maven.terraformersmc.com/releases/")
        maven("https://api.modrinth.com/maven")
    }

    dependencies {
        "minecraft"("com.mojang:minecraft:${project.properties["minecraft_version"]!!}")
        "implementation"("net.fabricmc:fabric-loader:${project.properties["fabric_loader_version"]!!}")
        "implementation"("net.fabricmc:fabric-language-kotlin:${project.properties["fabric_kotlin_version"]!!}")
    }

    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 25
    }

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25)
    }
}
