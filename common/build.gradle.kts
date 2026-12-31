loom {
    accessWidenerPath.set(file("src/main/resources/worldtools.accesswidener"))
}

dependencies {
    compileOnly("me.shedaniel.cloth:cloth-config-fabric:${project.properties["cloth_config_version"]}") {
        exclude(group = "net.fabricmc.fabric-api", module = "fabric-api")
    }
}
