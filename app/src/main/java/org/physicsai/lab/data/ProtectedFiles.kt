package org.physicsai.lab.data

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.*
import org.physicsai.core.ProtectedExport
import org.physicsai.core.Record

/** Only grant-backed document URIs. No secrets, plaintext temporary files or input URIs are persisted. */
internal class ProtectedFiles(private val resolver: ContentResolver) {
    suspend fun encrypt(record: Record, phrase: CharArray): ByteArray = try {
        withContext(Dispatchers.Default) { ProtectedExport.seal(record,phrase) }
    } finally { phrase.fill('\u0000') }

    suspend fun unlock(source: Uri, phrase: CharArray): ProtectedExport.Preview = try {
        withContext(Dispatchers.IO) {
            require(source.scheme==ContentResolver.SCHEME_CONTENT)
            val active = currentCoroutineContext()
            checkNotNull(resolver.openInputStream(source)).use {
                ProtectedExport.open(it,phrase) { active.ensureActive() }
            }
        }
    } finally { phrase.fill('\u0000') }

    suspend fun write(target: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        require(target.scheme==ContentResolver.SCHEME_CONTENT)
        ensureActive()
        checkNotNull(resolver.openOutputStream(target,"wt")).use { it.write(bytes) }
    }
}
