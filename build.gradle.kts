plugins {
    id("dev.nx.gradle.project-graph") version "0.1.27"
    id("org.springframework.boot") version "4.2.0" apply false
}

allprojects {
    apply(plugin = "dev.nx.gradle.project-graph")
}
