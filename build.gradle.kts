plugins {
    java
}

group = "io.github.huaxidesu"
version = "0.1.0"

repositories {
    mavenCentral()
}

// 宿主接口只用于编译，运行期由 AllMusic 提供。
// 可用 -PallMusicJar=... 覆盖；缺省取本机已部署的服务端 JAR。
val hostJar = providers.gradleProperty("allMusicJar").orElse(
    "D:/Game/Minecraft/Server/BC/plugins/[bungeecord]AllMusic_Server-4.3.2.jar"
)

dependencies {
    compileOnly(files(hostJar.get()))
    compileOnly("com.google.code.gson:gson:2.11.0")
    testImplementation(files(hostJar.get()))
    testImplementation("junit:junit:4.13.2")
    // 测试运行期需要真实 Gson；产物仍由宿主在运行期提供。
    testImplementation("com.google.code.gson:gson:2.11.0")
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(8)
    }
    compileTestJava {
        options.encoding = "UTF-8"
        options.release.set(8)
    }
    jar {
        // version 放在 src/main/resources 下，随资源一起进入 JAR 根目录。
        archiveFileName.set("bilibili-source-" + project.version + ".jar")
    }
    test {
        testLogging {
            events("passed", "failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}