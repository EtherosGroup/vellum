plugins {
    `java-library`
}

description = "Vellum core：注解、元模型、方言、连接池、Session、Repository"

dependencies {
    // 核心不依赖任何第三方库；SQLite 驱动只用于测试
    testImplementation("org.xerial:sqlite-jdbc:3.45.3.0")
}

tasks.jar {
    archiveBaseName.set("vellum-core")
}
