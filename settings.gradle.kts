pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://maven.mozilla.org/maven2/") }
    }
}

rootProject.name = "LocalAI"
include(":app", ":terminal-emulator", ":terminal-view")
project(":terminal-emulator").projectDir = file("/home/shado/Documents/linux-branch/termux-more/termux-app/terminal-emulator")
project(":terminal-view").projectDir = file("/home/shado/Documents/linux-branch/termux-more/termux-app/terminal-view")
