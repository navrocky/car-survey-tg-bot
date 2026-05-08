plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

repositories {
    mavenCentral()
}

kotlin {
    linuxX64 {
        compilations.getByName("main") {
            cinterops {
                create("opensslFix")
            }
        }
        binaries {
            executable {
                entryPoint = "main"
                linkerOpts("--allow-multiple-definition")
//                if (buildType == org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.DEBUG) {
//                    freeCompilerArgs += "-Xadd-light-debug=enable"
//                }
            }
        }
    }
    macosArm64 {
        binaries {
            executable {
                entryPoint = "main"
                linkerOpts("--allow-multiple-definition")
            }
        }
    }

    sourceSets {
        commonMain {
            resources.srcDir("src/commonMain/resources")
            dependencies {
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.curl)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)
                implementation(libs.kotlinx.coroutines)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.sqlx4k.postgres)
                implementation(libs.sqlx4k.sqlite)
                implementation(libs.kmp.logger)
            }
        }
    }
}
