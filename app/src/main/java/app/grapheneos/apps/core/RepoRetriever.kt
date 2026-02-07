package app.grapheneos.apps.core;

import android.util.Log
import app.grapheneos.apps.util.AtomicFile2
import app.grapheneos.apps.util.openConnection
import app.grapheneos.apps.util.readByteArray
import app.grapheneos.apps.util.readString
import app.grapheneos.apps.util.throwResponseCodeException
import app.grapheneos.apps.util.writeByteArray
import app.grapheneos.apps.util.writeString
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.net.HttpURLConnection.HTTP_OK
import java.nio.charset.StandardCharsets.UTF_8
import java.security.GeneralSecurityException

private const val METADATA_VERSION = 1
private const val CACHE_FILE_VERSION = 1

private const val MIN_TIMESTAMP = 1_714_000_000L

fun fetchRepo(currentRepo: Repo): Repo {
    val config = currentRepo.config
    val url = "${config.baseUrl}/metadata.$METADATA_VERSION.${config.keyVersion}.sjson"

    return if (!currentRepo.isDummy) {
        openConnection(null, url) {
            setRequestProperty("If-None-Match", currentRepo.eTag)
        }.use { conn ->
            when (conn.v.responseCode) {
                HTTP_OK -> {
                    fetchInner(config, conn.v,
                        // in case MIN_TIMESTAMP was updated
                        maxOf(currentRepo.timestamp, MIN_TIMESTAMP))
                }
                HTTP_NOT_MODIFIED -> {
                    currentRepo
                }
                else -> throwResponseCodeException(conn.v)
            }
        }
    } else {
        openConnection(null, url, {}).use { conn ->
            if (conn.v.responseCode != HTTP_OK) {
                throwResponseCodeException(conn.v)
            }

            fetchInner(config, conn.v, MIN_TIMESTAMP)
        }
    }
}

private fun fetchInner(config: RepoConfig, conn: HttpURLConnection, minTimestamp: Long): Repo {
    val eTag = conn.getHeaderField("ETag") ?: ""

    val unverifiedBytes = conn.inputStream.use {
        it.readBytes()
    }

    // format:
    // JSON as UTF-8 string
    // 1 byte of newline
    // 100 bytes of base64 encoded signature (its real size is 74 bytes)
    // 1 byte of newline

    val unverifiedJson: ByteArray = unverifiedBytes.copyOfRange(0, unverifiedBytes.size - 102)
    val signature: String =
        unverifiedBytes.copyOfRange(unverifiedBytes.size - 101, unverifiedBytes.size - 1)
            .toString(UTF_8)

    FileVerifier(config.publicKey).verifySignature(unverifiedJson, signature)

    val verifiedJson = unverifiedJson

    val repo = Repo(config, JSONObject(verifiedJson.toString(UTF_8)), eTag)

    if (repo.timestamp < minTimestamp) {
        throw GeneralSecurityException("repo downgrade")
    }

    val baos = ByteArrayOutputStream(verifiedJson.size + 100)
    DataOutputStream(baos).let {
        it.writeInt(CACHE_FILE_VERSION)
        it.writeString(eTag)
        it.writeByteArray(verifiedJson)
    }

    cacheFile(config).write(baos.toByteArray())

    return repo
}

fun getCachedRepos(): MergedRepo {
    return MergedRepo(repoConfigs.map { config ->
        try {
            getCachedRepo(config)
        } catch (t: Throwable) {
            Log.e("RepoRetriever", "unable to read ${config.id} cache", t)
            createDummy(config)
        }
    })
}

private fun getCachedRepo(config: RepoConfig): Repo {
    val bytes = cacheFile(config).read() ?: return createDummy(config)

    val dis = DataInputStream(ByteArrayInputStream(bytes))
    val fileVersion = dis.readInt()
    check(fileVersion <= CACHE_FILE_VERSION)

    val eTag = dis.readString()

    val json = dis.readByteArray().toString(UTF_8)
    check(dis.available() == 0)

    return Repo(config, JSONObject(json), eTag)
}

// make a dummy repo to remove the need to check for null Repo everywhere
private fun createDummy(config: RepoConfig): Repo {
    val jo = JSONObject().apply {
        put("time", MIN_TIMESTAMP)
        put("packages", JSONObject())
    }
    return Repo(config, jo, eTag = "", isDummy = true)
}

private fun cacheFile(config: RepoConfig) = AtomicFile2("repo-${config.id}")
