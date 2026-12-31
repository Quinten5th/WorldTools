val common = project(":common")
val commonMain = common.extensions.getByType<SourceSetContainer>()["main"]

base.archivesName.set("${base.archivesName.get()}-fabric")

loom {
    accessWidenerPath.set(common.extensions.getByType<net.fabricmc.loom.api.LoomGradleExtensionAPI>().accessWidenerPath)
    mods {
        register("worldtools") {
            sourceSet(sourceSets["main"])
            sourceSet(commonMain)
        }
    }
    runs {
        getByName("client") {
            ideConfigGenerated(true)
        }
    }
}

dependencies {
    implementation(common)
    implementation("net.fabricmc.fabric-api:fabric-api:${project.properties["fabric_api_version"]!!}")
    api("me.shedaniel.cloth:cloth-config-fabric:${project.properties["cloth_config_version"]}")
    api("com.terraformersmc:modmenu:${project.properties["mod_menu_version"]}")
}

tasks {
    processResources {
        val props = mapOf(
            "version" to project.version,
            "fabric_loader_version" to project.properties["fabric_loader_version"],
            "fabric_kotlin_version" to project.properties["fabric_kotlin_version"],
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") {
            expand(props)
        }
    }

    // Bundle the common module into the Fabric jar
    jar {
        dependsOn(common.tasks.named("classes"))
        from(commonMain.output)
    }
}
