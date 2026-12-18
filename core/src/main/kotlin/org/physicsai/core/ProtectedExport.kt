package org.physicsai.core

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.*

/** Portable, password-protected copy of a single public Record JSON.
 * Opening a file never creates a local observation, outcome or trusted model. */
object ProtectedExport {
    private val magic = byteArrayOf(80,65,73,88,1) // PAIX, version 1
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG = 16
    private const val HEADER = 5 + SALT + NONCE
    private const val ROUNDS = 600_000
    const val LIMIT = HEADER + StudyExchange.LIMIT + TAG

    class Preview internal constructor(val title: String, val notes: String, val schema: Int,
                                       val createdMs: Long, val json: String)

    fun valid(passphrase: CharSequence) =
        passphrase.length in 12..128 && passphrase.isNotBlank() && passphrase.none { it.isISOControl() }

    private fun cipher(mode: Int, passphrase: CharArray, header: ByteArray): Cipher {
        require(passphrase.size in 12..128 && passphrase.any { !it.isWhitespace() } &&
            passphrase.none { it.isISOControl() })
        val salt = header.copyOfRange(magic.size,magic.size+SALT)
        val spec = PBEKeySpec(passphrase,salt,ROUNDS,256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try {
                return Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(mode,SecretKeySpec(raw,"AES"),GCMParameterSpec(TAG*8,header,HEADER-NONCE,NONCE))
                    updateAAD(header)
                }
            } finally { raw.fill(0) }
        } finally { spec.clearPassword() }
    }

    /** Consumes and clears the caller's password buffer, including on failure. */
    fun seal(record: Record, passphrase: CharArray): ByteArray = try {
        val header = ByteArray(HEADER).also { SecureRandom().nextBytes(it) }
        magic.copyInto(header)
        val plain = record.encode().encodeToByteArray(throwOnInvalidSequence=true)
        try {
            require(plain.size<=StudyExchange.LIMIT)
            header+cipher(Cipher.ENCRYPT_MODE,passphrase,header).doFinal(plain)
        } finally { plain.fill(0) }
    } finally { passphrase.fill('\u0000') }

    fun open(input: InputStream, passphrase: CharArray, check: ()->Unit = {}): Preview = try {
        // Cap bytes before key derivation. No attacker-selected work factor or decompression.
        val bytes = ByteArray(LIMIT+1)
        var count = 0
        while (true) {
            check()
            val n = input.read(bytes,count,minOf(8192,bytes.size-count))
            if (n==-1) break
            require(n>0)
            count += n
            require(count<=LIMIT)
        }
        require(count>HEADER+TAG && magic.indices.all { bytes[it]==magic[it] })
        val decrypt = cipher(Cipher.DECRYPT_MODE,passphrase,bytes.copyOf(HEADER))
        check()
        val clear = decrypt.doFinal(bytes,HEADER,count-HEADER)
        try {
            val doc = StudyExchange.boundedDocument(ByteArrayInputStream(clear),check)
            val schema = doc.getValue("schema").jsonPrimitive.int
            val title = doc.getValue("title").jsonPrimitive
            val notes = doc.getValue("notes").jsonPrimitive
            require(schema in 1..10 && title.isString && title.content.isNotBlank() && title.content.length<=100)
            require(notes.isString && notes.content.length<=4000)
            val track = doc["track"]
            if (track!=null && track!=JsonNull) require(track.jsonObject["frames"]?.jsonArray.isNullOrEmpty())
            Preview(title.content,notes.content,schema,doc.getValue("createdMs").jsonPrimitive.long,
                clear.decodeToString(throwOnInvalidSequence=true))
        } finally { clear.fill(0) }
    } finally { passphrase.fill('\u0000') }
}
