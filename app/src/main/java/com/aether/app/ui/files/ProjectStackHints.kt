package com.aether.app.ui.files

// Manifest names indicate tooling, not installed versions or application languages.
private val manifests = linkedMapOf(
    "Gradle" to listOf("build.gradle.kts", "settings.gradle.kts", "build.gradle", "settings.gradle"),
    "Maven" to listOf("pom.xml"),
    "JavaScript" to listOf("package.json"),
    "TypeScript" to listOf("tsconfig.json"),
    "Python" to listOf("pyproject.toml", "requirements.txt", "Pipfile", "setup.py"),
    "Rust" to listOf("Cargo.toml"),
    "Go" to listOf("go.mod", "go.work"),
    "Ruby" to listOf("Gemfile"),
    "Dart" to listOf("pubspec.yaml"),
    "Swift" to listOf("Package.swift"),
    "PHP" to listOf("composer.json"),
    "Elixir" to listOf("mix.exs"),
    "CMake" to listOf("CMakeLists.txt"),
    "Docker" to listOf("Dockerfile", "compose.yaml", "compose.yml", "docker-compose.yml"),
)

private val knownNames = manifests.values.flatten().toSet()

internal fun projectStackHints(rootFiles: Sequence<String>): Map<String, List<String>> {
    val present = rootFiles.filter { it in knownNames }.toSet()
    return manifests.mapValues { (_, names) -> names.filter { it in present } }
        .filterValues { it.isNotEmpty() }
}
