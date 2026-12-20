plugins {
    java
}

group = "dev.mannequinmaster"
version = "2.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
}

// FLAT LAYOUT: every file sits in the project root (no src/ folders), so it uploads to GitHub in one drag.
sourceSets {
    main {
        java {
            setSrcDirs(listOf("."))
            include("*.java")
        }
        resources {
            setSrcDirs(emptyList<String>())
        }
    }
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
    }
    processResources {
        filteringCharset = "UTF-8"
        from(".") {
            include("plugin.yml", "config.yml")
        }
        from(".") {
            include("example-smp.txt", "hunter-ambush.txt")
            into("scripts")
        }
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }
}
