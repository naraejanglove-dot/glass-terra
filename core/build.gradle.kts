plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
    // 시뮬레이터(JUnit)는 1,000판 × 스테이지 1~10을 돌린 뒤 결과 표를 표준 출력으로 남긴다.
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.register<JavaExec>("simulate") {
    group = "verification"
    description = "스테이지 1~10 각 1,000판 자동 플레이 시뮬레이션을 실행하고 결과 표를 출력한다."
    mainClass.set("com.glassterra.core.sim.SimulatorMainKt")
    classpath = sourceSets["main"].runtimeClasspath
    args = (project.findProperty("games")?.toString() ?: "1000").split(" ")
}
