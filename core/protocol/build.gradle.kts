plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(libs.serialization.json)
    testImplementation(libs.junit)
}
tasks.test { systemProperty("droidflow.contracts", rootProject.file("protocol/v1/fixtures").absolutePath) }
detekt { buildUponDefaultConfig = true }

// Optional integration with a separately checked out macOS peer via stdin/stdout.
tasks.register<JavaExec>("interopPeer") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("org.droidflow.protocol.InteropPeerKt")
    standardInput = System.`in`
}
