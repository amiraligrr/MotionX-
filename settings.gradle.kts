pluginManagement {
    repositories {
        // Google Maven is not directly reachable from some networks; the Aliyun
        // mirror keeps builds reproducible in this environment. Google's official
        // repositories remain as secondary sources.
        maven("https://repo1.maven.org/maven2")
        maven("https://plugins.gradle.org/m2")
        maven("https://maven.aliyun.com/repository/google")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://repo1.maven.org/maven2")
        maven("https://plugins.gradle.org/m2")
        google()
        mavenCentral()
    }
}

rootProject.name = "MotionX"

include(":app")

include(":core:model")
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:data")
include(":core:storage")

include(":engine:effects")
include(":engine:video")
include(":engine:photo")
include(":engine:three")

include(":feature:home")
include(":feature:projects")
include(":feature:three")
include(":feature:video")
include(":feature:photo")
include(":feature:ai")
include(":feature:design")
include(":feature:settings")
include(":feature:about")

include(":integrations:billing")
include(":integrations:ads")
