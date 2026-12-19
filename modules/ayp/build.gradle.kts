plugins {
    id("com.android.library")
}

android {
    compileSdk = 37

    defaultConfig {
        minSdk = 21

        consumerProguardFiles("consumer-rules.pro")
    }

    namespace = "it.fast4x.androidyoutubeplayer"

    sourceSets {
        all {
            java.directories.add("src/$name/java")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

}


dependencies {
    implementation(libs.appcompat)
    implementation(libs.androidx.webkit)
    testImplementation(kotlin("test-junit"))
}
