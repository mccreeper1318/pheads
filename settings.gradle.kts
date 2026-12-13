rootProject.name = "pheads"

// Temporary source-based test dependency until MockBukkit publishes 26.4.
val mockBukkitDir = file("test-dependencies/mockbukkit")
val mockBukkitRevision = "0be79e60abe7aff020ddda097034a3119e835ad2"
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
