package com.example.config

enum class AppDataEnvironment(
    val label: String,
    val badge: String,
    val allowsProductionCloudSync: Boolean
) {
    LOCAL_TEST_FIXTURES(
        label = "Offline preview (Local Test Data)",
        badge = "Offline preview",
        allowsProductionCloudSync = false
    ),
    FIRESTORE_EMULATOR(
        label = "Firebase Emulator (demo-propsetu-local)",
        badge = "Emulator preview",
        allowsProductionCloudSync = false
    ),
    LIVE_FIREBASE(
        label = "Live Firebase",
        badge = "Live Firebase",
        allowsProductionCloudSync = true
    );

    companion object {
        fun fromStored(raw: String?): AppDataEnvironment =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: LIVE_FIREBASE
    }
}
