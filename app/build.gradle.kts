plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

val releaseKeystore: String? = System.getenv("MINDY_KEYSTORE")

/**
 * مسار «جنب القديمة»: معرّف حزمة منفصل واسم ظاهر منفصل، من غير أي مفتاح ومن غير نشر.
 * البناء العادي ما بيتغيرش (com.mindy.app). النسخة الجانبية بتتبني بـ:
 *   ./gradlew assembleRelease -PmindyAppId=com.mindy.app.v2 "-PmindyAppLabel=MINDY 2"
 * معرّف مختلف معناه تطبيق تاني عند أندرويد، فبيتثبت جنب 1.0.5 بدون أي تعارض،
 * والبيانات بتتنقل بينهم بملف النسخة الاحتياطية.
 */
val sideAppId: String? = (project.findProperty("mindyAppId") as String?)?.takeIf { it.isNotBlank() }
val sideAppLabel: String = (project.findProperty("mindyAppLabel") as String?)?.takeIf { it.isNotBlank() }
    ?: "@string/app_name"

/**
 * إصدار «جنب القديمة» بيعلن نفسه 2.0 في «حول التطبيق»، والبناء العادي بيفضل على رقمه الحالي.
 * الرقم ممكن يتحدد صريحًا بـ -PmindyVersionName.
 */
val sideVersionName: String? = if (sideAppId == null) null else {
    (project.findProperty("mindyVersionName") as String?)?.takeIf { it.isNotBlank() } ?: "2.0"
}

android {
    namespace = "com.mindy.app"
    compileSdk = 34

    defaultConfig {
        applicationId = sideAppId ?: "com.mindy.app"
        // الاسم الظاهر: الافتراضي من strings.xml، والنسخة الجانبية بتاخد الاسم اللي يتبعت لها.
        manifestPlaceholders["appLabel"] = sideAppLabel
        minSdk = 26
        targetSdk = 34
        // رقم الإصدار: الافتراضي 7، والنسخة الجانبية بترفع الرقم عن النسخة الموقعة الحالية.
        versionCode = (project.findProperty("mindyVersionCode") as String?)?.toIntOrNull() ?: 7
        // اسم الإصدار: أي قيمة صريحة بـ -PmindyVersionName بتغلب، وإلا اسم نسخة 2.0، وإلا الافتراضي.
        versionName = (project.findProperty("mindyVersionName") as String?)?.takeIf { it.isNotBlank() }
            ?: sideVersionName ?: "1.0.6"
        vectorDrawables { useSupportLibrary = true }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // التوقيع بياخد قيمه من البيئة أولًا، وبعدها من خصائص Gradle
        // (%USERPROFILE%\.gradle\gradle.properties أو -P)، عشان كلمة السر ما تتكتبش
        // في سطر الأوامر ولا تتحفظ في history الطرفية.
        // مصدر واحد للتوقيع: خاصية Gradle هي الأساس، والبيئة بديل لما الخاصية مش موجودة.
        // لو الاتنين موجودين ومختلفين البناء بيفشل برسالة واضحة بدل ما يتجاهل واحد بصمت.
        // الرسالة ما بتطبعش القيم نفسها، بس بتقول أي مفتاح اختلف.
        fun secret(env: String, prop: String): String? {
            val fromProperty = (project.findProperty(prop) as String?)?.takeIf { it.isNotBlank() }
            val fromEnv = System.getenv(env)?.takeIf { it.isNotBlank() }
            if (fromProperty != null && fromEnv != null && fromProperty != fromEnv) {
                throw GradleException(
                    "إعداد التوقيع متعارض في «$prop»: الخاصية ومتغير البيئة «$env» مختلفين. " +
                        "سيب واحد بس (الأفضل الخاصية في gradle.properties)."
                )
            }
            return fromProperty ?: fromEnv
        }

        val storePath = secret("MINDY_KEYSTORE", "mindyKeystore")
        if (storePath != null) {
            create("release") {
                storeFile = file(storePath)
                storePassword = secret("MINDY_STORE_PASSWORD", "mindyStorePassword")
                keyAlias = secret("MINDY_KEY_ALIAS", "mindyKeyAlias")
                keyPassword = secret("MINDY_KEY_PASSWORD", "mindyKeyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // مهم: بنربط التوقيع لو الإعداد اتعمل من أي مصدر (خاصية Gradle أو البيئة).
            // قبل كده كان بيربط لو متغير البيئة بس، فقيمة -P كانت بتتعمل وتتجاهل بصمت
            // والنتيجة APK غير موقّع من غير أي تحذير.
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs = freeCompilerArgs + listOf("-opt-in=kotlin.RequiresOptIn")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    sourceSets.getByName("test").resources.srcDirs("$projectDir/schemas")

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // كل كلاس اختبار في JVM جديد: يمنع تلوث الحالة بين الاختبارات (نفس قاعدة البيانات)
            // ويمنع نفاد الذاكرة في الجولة الكاملة.
            it.forkEvery = 1
            it.maxHeapSize = System.getenv("MINDY_TEST_HEAP") ?: "1024m"
            it.jvmArgs(
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-opens=java.base/java.lang=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED",
                "--add-opens=java.base/java.nio=ALL-UNNAMED"
            )
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
    testImplementation("androidx.test.ext:junit:1.1.5")
    // اختبار واجهة حقيقي (Compose UI test) على Robolectric — من الكاش، أوفلاين
    testImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.6.7")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.6.7")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}
