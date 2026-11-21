plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false
}

tasks.register("gitCmd") {
    doLast {
        val script = file(".git/run_git.sh")
        if (!script.exists()) {
            script.writeText("git status\n")
        }
        val process = ProcessBuilder("bash", script.absolutePath)
            .directory(rootDir)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor()
        file(".git/git_cmd_output.txt").writeText("EXIT: ${process.exitValue()}\n$output")
        if (process.exitValue() != 0) {
            throw GradleException("Git failed (exit ${process.exitValue()}):\n$output")
        }
    }
}
