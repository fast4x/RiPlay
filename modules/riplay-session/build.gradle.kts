plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // Sessione di gruppo RiPlay (coda condivisa LAN): modulo JVM puro, stessa
    // impronta di relayserver/riplay-bridge. Nessuna dipendenza Android:
    // consumato da androidApp e dal target desktop (composeApp jvmMain).
    //
    // Non apre porte proprie: sessionEndpoints() viene montato DENTRO
    // l'applicazione Ktor del RelayServer tramite extraModules (stessa porta,
    // stesso processo). La pagina ospite e' in src/main/resources/web/guest.html.
    //
    // api: le firme pubbliche espongono tipi Ktor (Application.sessionEndpoints).
    api(libs.ktor.server.cio)

    implementation(libs.kotlin.coroutines)

    // Solo kotlinx-serialization-json (per l'encoding manuale di snapshot e
    // comandi): NON installiamo ContentNegotiation, che nell'app del relay e'
    // gia' installato dal bridge Music Assistant (DuplicatePluginException).
    implementation(libs.ktor.serialization.json)

    testImplementation(kotlin("test"))
    // testApplication (E2E HTTP su JVM, senza porte/socket reali)
    testImplementation(libs.ktor.server.test.host)
}

tasks.test {
    useJUnitPlatform()
}
