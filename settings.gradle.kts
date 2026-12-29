pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Pref GM"
include(":app")

include(":core:model", ":core:rules", ":core:scoring", ":core:engine", ":core:ai", ":data")
