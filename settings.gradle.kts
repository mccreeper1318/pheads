rootProject.name = "pheads"

// Pass the exact same API version to the root and included MockBukkit build.
// CLI project properties are shared across composite builds; root properties files are not.
val paperBetaVersion = "26.4.1.build.90-beta"
check(gradle.startParameter.projectProperties["paper.api.full-version"] == paperBetaVersion) {
    "Build with -Ppaper.api.full-version=$paperBetaVersion so MockBukkit and PHeads use the same API."
}

// Temporary source-based test dependency until MockBukkit publishes 26.4.
val mockBukkitDir = file("test-dependencies/mockbukkit")
val mockBukkitRevision = "cb6613273063bbcde78e5773d5d897b03bf79031"
if (!mockBukkitDir.resolve(".git").exists()) {
    error("Missing pinned MockBukkit 26.4 checkout. Follow the Building from source instructions in README.md.")
}
val checkedOutRevision = providers.exec {
    workingDir(mockBukkitDir)
    commandLine("git", "rev-parse", "HEAD")
}.standardOutput.asText.get().trim()
check(checkedOutRevision == mockBukkitRevision) {
    "MockBukkit checkout must be at $mockBukkitRevision (found $checkedOutRevision)."
}
includeBuild(mockBukkitDir) {
    dependencySubstitution {
        substitute(module("org.mockbukkit.mockbukkit:mockbukkit-v26.4")).using(project(":"))
    }
}
