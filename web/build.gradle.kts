import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// The website. Nearly everything on it is in the shared module.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "hearthcase"
        browser {
            commonWebpackConfig { outputFileName = "hearthcase.js" }
        }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":shared"))
        }
    }
}
