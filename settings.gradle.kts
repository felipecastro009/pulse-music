pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // NewPipeExtractor (GPL-3.0, DEC-RAES-016/017) is published only on JitPack; nothing else may resolve from it,
        // and its groups resolve only from JitPack, so a failing Google/Maven Central mirror cannot block them.
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter {
                includeGroup("com.github.TeamNewPipe")
                includeGroup("com.github.TeamNewPipe.NewPipeExtractor")
            }
        }
        google(); mavenCentral()
    }
}
rootProject.name = "ResonanceExpressive"
include(":app")
