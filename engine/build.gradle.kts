import javax.inject.Inject
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.maritime.engine"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.jna) { artifact { type = "aar" } }
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

/** Builds `rust/` for Android with cargo-ndk and generates the Kotlin bindings with UniFFI. */
abstract class CargoBuild @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val workspace: DirectoryProperty

    @get:Internal
    abstract val targetDir: DirectoryProperty

    @get:OutputDirectory
    abstract val jniDir: DirectoryProperty

    @get:OutputDirectory
    abstract val kotlinDir: DirectoryProperty

    @TaskAction
    fun build() {
        jniDir.get().asFile.deleteRecursively()
        kotlinDir.get().asFile.deleteRecursively()
        val env = mapOf("CARGO_TARGET_DIR" to targetDir.get().asFile.absolutePath)
        exec.exec {
            workingDir = workspace.get().asFile
            environment(env)
            commandLine(
                "cargo", "ndk", "-t", "arm64-v8a", "-t", "x86_64", "-o", jniDir.get().asFile.absolutePath,
                "build", "--release", "-p", "maritime-ffi", "--lib",
            )
        }
        // Both libraries carry the same UniFFI metadata, so one is enough to generate from.
        // The generator runs on this PC only. With --release, its full link-time optimisation took over a minute on every Rust change.
        exec.exec {
            workingDir = workspace.get().asFile
            environment(env)
            commandLine(
                "cargo", "run", "-p", "maritime-ffi", "--bin", "uniffi-bindgen", "--",
                "generate", "--library", jniDir.file("arm64-v8a/libmaritime_ffi.so").get().asFile.absolutePath,
                "--language", "kotlin", "--no-format", "--out-dir", kotlinDir.get().asFile.absolutePath,
            )
        }
    }
}

val cargoBuild = tasks.register<CargoBuild>("cargoBuild") {
    val rust = rootProject.layout.projectDirectory.dir("rust")
    workspace.set(rust)
    sources.from(rust.asFileTree.matching { exclude("target/**") })
    targetDir.set(layout.buildDirectory.dir("rust/target"))
    jniDir.set(layout.buildDirectory.dir("rust/jniLibs"))
    kotlinDir.set(layout.buildDirectory.dir("rust/kotlin"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(cargoBuild, CargoBuild::jniDir)
        variant.sources.kotlin?.addGeneratedSourceDirectory(cargoBuild, CargoBuild::kotlinDir)
    }
}
