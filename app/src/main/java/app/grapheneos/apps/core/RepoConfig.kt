package app.grapheneos.apps.core

import app.grapheneos.apps.BuildConfig

class RepoConfig(
    val id: String,
    val baseUrl: String,
    val publicKey: String,
    val keyVersion: String,
)

val repoConfigs: List<RepoConfig> = buildList {
    add(RepoConfig(
        id = "grapheneos",
        baseUrl = BuildConfig.GRAPHENEOS_REPO_BASE_URL,
        publicKey = BuildConfig.GRAPHENEOS_REPO_PUBLIC_KEY,
        keyVersion = BuildConfig.GRAPHENEOS_REPO_KEY_VERSION,
    ))

    val baseUrl = BuildConfig.BENZENEOS_REPO_BASE_URL
    val publicKey = BuildConfig.BENZENEOS_REPO_PUBLIC_KEY
    if (baseUrl.isNotEmpty() || publicKey.isNotEmpty()) {
        require(baseUrl.isNotEmpty() && publicKey.isNotEmpty())
        add(RepoConfig(
            id = "benzeneos",
            baseUrl = baseUrl,
            publicKey = publicKey,
            keyVersion = BuildConfig.BENZENEOS_REPO_KEY_VERSION,
        ))
    }
}
