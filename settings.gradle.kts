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
        // https://github.com/tribalfs/sesl-androidx#usage
        val packageUser = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR"))
        val packageToken = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_PACKAGES_TOKEN"))
        maven("https://maven.pkg.github.com/tribalfs/oneui-design") {
            name = "OneUiDesign"
            content { includeGroup("io.github.tribalfs") }
            credentials {
                username = packageUser.orNull
                password = packageToken.orNull
            }
        }
        maven("https://maven.pkg.github.com/tribalfs/sesl-androidx") {
            name = "SeslAndroidx"
            content { includeGroupByRegex("sesl\\.androidx\\..*") }
            credentials {
                username = packageUser.orNull
                password = packageToken.orNull
            }
        }
        maven("https://maven.pkg.github.com/tribalfs/sesl-material-components-android") {
            name = "SeslMaterial"
            content { includeGroup("sesl.com.google.android.material") }
            credentials {
                username = packageUser.orNull
                password = packageToken.orNull
            }
        }
    }
}

rootProject.name = "VideoLib"
include(":app")
