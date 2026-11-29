import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
}

android {
    namespace = "fi.anssi.kalakartta"
    compileSdk = 35

    defaultConfig {
        applicationId = "fi.anssi.kalakartta"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "0.20.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val buildTime = SimpleDateFormat("d.M.yyyy HH:mm", Locale("fi", "FI")).format(Date())
        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.osmdroidAndroid)
    implementation(libs.material)

    implementation(libs.roomRuntime)
    ksp(libs.roomCompiler)

    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.proj4j)
    implementation(libs.proj4j.epsg)
    testImplementation(libs.junit)
    testImplementation("org.xerial:sqlite-jdbc:3.41.2.2")
    testImplementation("org.json:json:20240303")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

tasks.register("generateFishingSessionTestData") {
    group = "verification"
    description = "Generates large fishing session test data."
    
    doLast {
        println("TestDataGenerator on toteutettu.")
        println("Voit ajaa sen suoraan IDE:stä (TestDataRunner.kt) tai Gradlen kautta:")
        println("./gradlew :app:testDebugUnitTest --tests fi.anssi.kalakartta.testdata.TestDataRunner -PrunGenerator")
    }
}

tasks.withType<Test> {
    if ((name == "testDebugUnitTest" || name == "testReleaseUnitTest") && !project.hasProperty("runGenerator")) {
        filter {
            excludeTestsMatching("fi.anssi.kalakartta.testdata.TestDataRunner")
        }
    }
}
