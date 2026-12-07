// Top-level build file where you can add configuration options common to all sub-projects/modules.
// Dependabot: fuerza versiones parcheadas de librerias transitivas del classpath
// de los plugins (AGP 9.1.1 y tooling). Sin esto, el grafo resuelve netty 4.1.110,
// bcprov 1.79, guava 33.4.8-jre, etc., con 57 alertas.
buildscript {
    dependencies {
        constraints {
            classpath("com.google.guava:guava:33.7.2-jre")
            classpath("io.netty:netty-buffer:4.1.137.Final")
            classpath("io.netty:netty-codec:4.1.137.Final")
            classpath("io.netty:netty-codec-http:4.1.137.Final")
            classpath("io.netty:netty-codec-http2:4.1.137.Final")
            classpath("io.netty:netty-codec-socks:4.1.137.Final")
            classpath("io.netty:netty-common:4.1.137.Final")
            classpath("io.netty:netty-handler:4.1.137.Final")
            classpath("io.netty:netty-handler-proxy:4.1.137.Final")
            classpath("io.netty:netty-resolver:4.1.137.Final")
            classpath("io.netty:netty-transport:4.1.137.Final")
            classpath("io.netty:netty-transport-native-unix-common:4.1.137.Final")
            classpath("org.bouncycastle:bcprov-jdk18on:1.85")
            classpath("org.bouncycastle:bcpkix-jdk18on:1.84")
            classpath("org.bouncycastle:bcutil-jdk18on:1.85")
            classpath("org.bitbucket.b_c:jose4j:0.9.6")
            classpath("org.jdom:jdom2:2.0.6.1")
            classpath("org.apache.commons:commons-lang3:3.18.0")
            classpath("org.apache.httpcomponents:httpclient:4.5.14")
        }
    }
}
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}
