// The 3D scenes: a small OpenGL engine and the same shaders as the web app.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.man0s.kaimaki.scenes"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

/** Copies the shaders of the web app, without their comments. */
abstract class CopyShaders : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val shaders: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val out: DirectoryProperty

    @TaskAction
    fun copy() {
        val dir = out.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        for (file in shaders) {
            val lines = file.readLines().map { it.substringBefore("//").trim() }.filter { it.isNotEmpty() }
            dir.resolve(file.name).writeText(lines.joinToString("\n", postfix = "\n"))
        }
    }
}

val copyShaders = tasks.register<CopyShaders>("copyShaders") {
    shaders.from(fileTree(rootDir.resolve("../src/gl")) { include("*.frag", "*.glsl") })
}
androidComponents.onVariants { it.sources.assets?.addGeneratedSourceDirectory(copyShaders, CopyShaders::out) }

dependencies {
    implementation(project(":domain"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
}
