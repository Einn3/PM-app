pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

// Dependabot (51 alertas al 2026-12-27): las versiones vulnerables de netty,
// Bouncy Castle, guava, commons-lang3 y httpclient no son runtime del APK;
// entran por el tooling de AGP (builder/sdk-common, lint, UTP/testing-platform
// con grpc-netty 1.57.2) y por procesadores ksp (room/moshi). Las constraints
// de implementation/classpath (PR #13) no alcanzan esas configuraciones
// internas ni el classpath de plugins, asi que el grafo seguia mostrando
// netty 4.1.110/4.1.93, bcprov 1.79, guava 32.0.1/33.2.1/33.3.1-jre,
// commons-lang3 3.16.0 y httpclient 4.5.6. Forzar las versiones parcheadas
// en TODA configuracion de cada proyecto y de su buildscript (plugins)
// cubre tambien test/androidTest/ksp/lint sin duplicar listas por modulo.
// force() no agrega dependencias: solo fija la version si el modulo aparece.
gradle.beforeProject {
  val patched =
      listOf(
          "com.google.guava:guava:33.7.2-jre",
          "io.netty:netty-buffer:4.1.137.Final",
          "io.netty:netty-codec:4.1.137.Final",
          "io.netty:netty-codec-http:4.1.137.Final",
          "io.netty:netty-codec-http2:4.1.137.Final",
          "io.netty:netty-codec-socks:4.1.137.Final",
          "io.netty:netty-common:4.1.137.Final",
          "io.netty:netty-handler:4.1.137.Final",
          "io.netty:netty-handler-proxy:4.1.137.Final",
          "io.netty:netty-resolver:4.1.137.Final",
          "io.netty:netty-transport:4.1.137.Final",
          "io.netty:netty-transport-native-unix-common:4.1.137.Final",
          "org.bouncycastle:bcprov-jdk18on:1.85",
          "org.bouncycastle:bcpkix-jdk18on:1.84",
          "org.bouncycastle:bcutil-jdk18on:1.85",
          "org.bitbucket.b_c:jose4j:0.9.6",
          "org.jdom:jdom2:2.0.6.1",
          "org.apache.commons:commons-lang3:3.18.0",
          "org.apache.httpcomponents:httpclient:4.5.14",
      )
  configurations.configureEach { resolutionStrategy { force(patched) } }
  buildscript.configurations.configureEach { resolutionStrategy { force(patched) } }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "My Application"

include(":app")
