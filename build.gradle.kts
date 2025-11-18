import org.apache.tools.ant.filters.ReplaceTokens
import org.jetbrains.changelog.Changelog
import org.jetbrains.changelog.markdownToHTML
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java") // Java support
    id("org.jetbrains.kotlin.plugin.serialization") version "1.9.25" // Kotlin serialization plugin
    id("io.sentry.jvm.gradle") version "5.3.0"
    alias(libs.plugins.kotlin) // Kotlin support
    alias(libs.plugins.intelliJPlatform) // IntelliJ Platform Gradle Plugin
    alias(libs.plugins.changelog) // Gradle Changelog Plugin
    alias(libs.plugins.qodana) // Gradle Qodana Plugin
    alias(libs.plugins.kover) // Gradle Kover Plugin
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

// Set the JVM language level used to build the project.
kotlin {
    jvmToolchain(17)
}

// Configure project's dependencies
repositories {
    mavenLocal()
    mavenCentral()

    // IntelliJ Platform Gradle Plugin Repositories Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-repositories-extension.html
    intellijPlatform {
        defaultRepositories()
    }
}

// Dependencies are managed with Gradle version catalog - read more: https://docs.gradle.org/current/userguide/platforms.html#sub:version-catalog
dependencies {
    implementation("org.eclipse.jgit:org.eclipse.jgit:7.1.0.202411261347-r")
    implementation("org.slf4j:slf4j-api:2.0.9")
    implementation("org.slf4j:slf4j-simple:2.0.9")
    implementation("com.mixpanel:mixpanel-java:1.5.2")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:3.0.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp-sse:4.9.3") // Add this line for EventSource support
    implementation("org.json:json:20210307")
    implementation("io.github.java-diff-utils:java-diff-utils:4.12")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("io.modelcontextprotocol:kotlin-sdk:0.6.0") {
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
    }
    implementation("io.github.jan-tennert.supabase:auth-kt:3.2.0-beta-2") {
        // HACK ALERT: We are forced to remove transitive dependencies on kotlinx.coroutines
        // see https://plugins.jetbrains.com/docs/intellij/using-kotlin.html#coroutinesLibraries
        // This is very annoying and causes all @Services to fail with "missing constructor" (unhelpful error)
        // To debug transitive dependencies that may be getting kotlinx.coroutines
        // use ./gradlew dependencies | grep coroutines > deps.txt
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
        exclude("io.ktor", "ktor-client-core")
        exclude("io.ktor", "ktor-client-core-jvm")
    }
    implementation("io.github.jan-tennert.supabase:realtime-kt:3.1.4") {
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
        exclude("io.ktor", "ktor-client-core")
        exclude("io.ktor", "ktor-client-core-jvm")
    }
    implementation("io.github.jan-tennert.supabase:postgrest-kt:3.1.4") {
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
        exclude("io.ktor", "ktor-client-core")
        exclude("io.ktor", "ktor-client-core-jvm")
    }
    implementation("io.ktor:ktor-client-okhttp:3.1.1") {
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
    }
    implementation("io.ktor:ktor-client-logging:3.1.1") {
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-bom")
    }
    // JavaZoom BasicPlayer stack for MP3 support
    implementation("com.googlecode.soundlibs:basicplayer:3.0.0.0")
    implementation("com.googlecode.soundlibs:mp3spi:1.9.5.3")
    implementation("com.googlecode.soundlibs:jlayer:1.0.1.4")
    implementation("com.googlecode.soundlibs:tritonus-share:0.3.7.4")
    implementation("org.fusesource.jansi:jansi:2.4.1")
//    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.25")
//    implementation("org.jetbrains.kotlin:kotlin-reflect:1.9.25")
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.10")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")

    // IntelliJ Platform Gradle Plugin Dependencies Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        create(providers.gradleProperty("platformType"), providers.gradleProperty("platformVersion"))

        // Plugin Dependencies. Uses `platformBundledPlugins` property from the gradle.properties file for bundled IntelliJ Platform plugins.
        bundledPlugins(providers.gradleProperty("platformBundledPlugins").map { it.split(',') })

        // Plugin Dependencies. Uses `platformPlugins` property from the gradle.properties file for plugin from JetBrains Marketplace.
        plugins(providers.gradleProperty("platformPlugins").map { it.split(',') })

        instrumentationTools()
        pluginVerifier()
        zipSigner()
        testFramework(TestFrameworkType.Platform)
    }
    implementation(kotlin("stdlib-jdk8"))
    implementation(libs.jtokkit)
    // Handlebars for slash commands with arguments
    implementation("com.github.jknack:handlebars:4.4.0")
    // JSVG for rendering SVGs in Swing
    implementation("com.github.weisj:jsvg:2.0.0")
    // Tree-sitter Java bindings + Kotlin grammar for syntax-aware truncation (follow-ups)
    implementation("io.github.bonede:tree-sitter:0.25.3")
    implementation("io.github.bonede:tree-sitter-kotlin:0.3.8.1")
}

// Configure IntelliJ Platform Gradle Plugin - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-extension.html
intellijPlatform {
    buildSearchableOptions = false

    pluginConfiguration {
        version = providers.gradleProperty("pluginVersion")

        // Extract the <!-- Plugin description --> section from README.md and provide for the plugin's manifest
        description = providers.fileContents(layout.projectDirectory.file("README.md")).asText.map {
            val start = "<!-- Plugin description -->"
            val end = "<!-- Plugin description end -->"

            with(it.lines()) {
                if (!containsAll(listOf(start, end))) {
                    throw GradleException("Plugin description section not found in README.md:\n$start ... $end")
                }
                subList(indexOf(start) + 1, indexOf(end)).joinToString("\n").let(::markdownToHTML)
            }
        }

        val changelog = project.changelog // local variable for configuration cache compatibility
        // Get the latest available change notes from the changelog file
        changeNotes = providers.gradleProperty("pluginVersion").map { pluginVersion ->
            with(changelog) {
                renderItem(
                    (getOrNull(pluginVersion) ?: getUnreleased())
                        .withHeader(false)
                        .withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = providers.gradleProperty("pluginUntilBuild")
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // The pluginVersion is based on the SemVer (https://semver.org) and supports pre-release labels, like 2.1.7-alpha.3
        // Specify pre-release label to publish the plugin in a custom Release Channel automatically. Read more:
        // https://plugins.jetbrains.com/docs/intellij/deployment.html#specifying-a-release-channel
        channels = providers.gradleProperty("pluginVersion").map { listOf(it.substringAfter('-', "").substringBefore('.').ifEmpty { "default" }) }
    }

    pluginVerification {
        ides {
            recommended()
        }
    }
}

// Configure Gradle Changelog Plugin - read more: https://github.com/JetBrains/gradle-changelog-plugin
changelog {
    groups.empty()
    repositoryUrl = providers.gradleProperty("pluginRepositoryUrl")
}

// Configure Gradle Kover Plugin - read more: https://github.com/Kotlin/kotlinx-kover#configuration
kover {
    reports {
        total {
            xml {
                onCheck = true
            }
        }
    }
}

tasks {
    register("rerenderConsoleDemo") {
        group = "verification"
        description = "Fails the build with a real exception (prints stacktrace)"
        doLast { throw org.gradle.api.GradleException("Boom (demo)") }
    }

    wrapper {
        gradleVersion = providers.gradleProperty("gradleVersion").get()
    }

    publishPlugin {
        dependsOn(patchChangelog)
    }

    runIde {
//        dependsOn("rerenderConsoleDemo")
        // Uncomment this if you want to test dynamic plugin support
        // https://plugins.jetbrains.com/docs/intellij/dynamic-plugins.html#logging
//        systemProperty("ide.plugins.snapshot.on.unload.fail", "true")
//        jvmArgs("-XX:+UnlockDiagnosticVMOptions")
        systemProperty("env", "local")
    }

    val obfuscatedJar = layout.buildDirectory.file("libs/${project.name}-$version-obfuscated.jar")
    val zkmscriptFile = layout.buildDirectory.file("zkmscript.txt")
    val zkmscriptTemplate = layout.projectDirectory.file("scripts/zkmscript-template.txt")

    // Resolve the compile classpath during the configuration phase
    val compileClasspathFiles = configurations.compileClasspath.get().files
    val jmodsDir = File("${System.getProperty("java.home")}/jmods/")
    val jmodsFiles = if (jmodsDir.exists()) jmodsDir.listFiles()?.toList() ?: emptyList() else emptyList()
    val classPathFiles = compileClasspathFiles + jmodsFiles

    register<Copy>("generateZkmScript") {
        dependsOn(composedJar)
        group = "build"
        description = "Generate ZKM script file"

        val inputJarFile = composedJar.get().archiveFile.get().asFile
        val inputJarString = inputJarFile.absolutePath.replace("\\", "/")
        val outputJarString = obfuscatedJar.get().asFile.absolutePath.replace("\\", "/")
        val pluginVersionString = project.version.toString()

        val classPathString = classPathFiles.joinToString(separator = "\n") { file ->
            "${if (classPathFiles.first() == file) "" else "        "}\"${file.absolutePath.replace("\\", "/")}\""
        }

        from(zkmscriptTemplate) // Source template file
        into(zkmscriptFile.get().asFile.parentFile) // Destination directory

        rename { zkmscriptFile.get().asFile.name } // Rename the copied file

        // Replace placeholders in the template with actual values
        filteringCharset = "UTF-8"

        filter<ReplaceTokens>("tokens" to mapOf(
            "INPUT_JAR" to inputJarString,
            "OUTPUT_JAR" to outputJarString,
            "CLASSPATH" to classPathString,
            "PLUGIN_VERSION" to pluginVersionString
        ), "beginToken" to "{{", "endToken" to "}}")
    }

    val obfuscate by registering(JavaExec::class) {
        dependsOn(named("generateZkmScript"))
        group = "build"
        description = "Obfuscate the plugin JAR using Zelix KlassMaster"

        val zelixJar = "$projectDir/scripts/zkmeval/ZKM.jar"
        val zkmscriptPath = zkmscriptFile.get().asFile.absolutePath

        inputs.file(composedJar.get().archiveFile)
        inputs.file(zkmscriptFile)
        outputs.file(obfuscatedJar)

        mainClass.set("-jar")
        classpath = files(zelixJar)

        args = listOf(
            zelixJar,
            "-v",
            zkmscriptPath,
        )
    }

    prepareSandbox {
        if (providers.gradleProperty("skipObfuscation").orNull?.toBoolean() == false) {
            pluginJar = obfuscatedJar
            dependsOn(obfuscate)
        }
    }
}

intellijPlatformTesting {
    runIde {
        register("runIdeForUiTests") {
            task {
                // Uncomment this if you want to test dynamic plugin support
                // https://plugins.jetbrains.com/docs/intellij/dynamic-plugins.html#logging
//                systemProperty("ide.plugins.snapshot.on.unload.fail", "true")
//                jvmArgs("-XX:+UnlockDiagnosticVMOptions")
                jvmArgumentProviders += CommandLineArgumentProvider {
                    listOf(
                        "-Drobot-server.port=8082",
                        "-Dide.mac.message.dialogs.as.sheets=false",
                        "-Djb.privacy.policy.text=<!--999.999-->",
                        "-Djb.consents.confirmation.enabled=false",
                    )
                }
            }

            plugins {
                robotServerPlugin()
            }
        }

        register("generateEvalDataset") {
            task {
                group = "intellij platform"
                description = "Generate autocomplete evaluation dataset in sandbox IDE"

                // Get parameters from project properties or use defaults
                // Use the current plugin project as the default project to analyze
                val projectPath = project.findProperty("projectPath")?.toString()
                    ?: project.projectDir.absolutePath
                val outputPath = project.findProperty("outputPath")?.toString()
                    ?: "autocomplete_dataset/dataset.json"
                val targetPath = project.findProperty("targetPath")?.toString()
                    ?: "src/main/kotlin/com/github/firebender/androidstudiocopilot"

                // Pass properties to the IDE via system properties
                systemProperty("firebender.generateEvalDataset", "true")
                systemProperty("firebender.outputPath", outputPath)
                systemProperty("firebender.targetPath", targetPath)
                // Pass the plugin project directory so files are saved to the right place
                systemProperty("firebender.pluginProjectPath", project.projectDir.absolutePath)

                // Pass the target project path as a system property, not as a program arg
                // to avoid launching LightEdit when IDE is started with a file path.
                systemProperty("firebender.targetProjectPath", projectPath)

                // Do not pass command line args. The startup activity will open the target project programmatically.
            }
        }

        register("runAutocompleteEval") {
            task {
                group = "intellij platform"
                description = "Run autocomplete evaluation in sandbox IDE and write results inline"

                val projectPath = project.findProperty("projectPath")?.toString()
                    ?: project.projectDir.absolutePath
                val datasetPath = project.findProperty("datasetPath")?.toString()
                    ?: "autocomplete_dataset/dataset_20251012_141905.json"
                val outputPath = project.findProperty("outputPath")?.toString()
                    ?: "autocomplete_dataset/retrieval_results.json"
                val retrievalOnly =
                    project.findProperty("retrievalOnly")?.toString()?.toBoolean() ?: false

                systemProperty("firebender.runEvaluation", "true")
                systemProperty("firebender.datasetPath", datasetPath)
                systemProperty("firebender.outputPath", outputPath)
                systemProperty("firebender.retrievalOnly", retrievalOnly.toString())
                systemProperty("firebender.pluginProjectPath", project.projectDir.absolutePath)

                // Pass the target project path as a system property, not as a program arg
                // to avoid launching LightEdit when IDE is started with a file path.
                systemProperty("firebender.targetProjectPath", projectPath)
            }
        }
    }
}
