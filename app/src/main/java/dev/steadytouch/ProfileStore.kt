package dev.steadytouch

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties.*
import android.util.AtomicFile
import java.io.*
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

val Context.prefs get() = getSharedPreferences("controls", Context.MODE_PRIVATE)
fun Context.flag(key: String, default: Boolean = false) = prefs.getBoolean(key, default)
fun Context.options() = Options(flag("aim",true),flag("repeat",true),prefs.getInt("strength",50))

object ProfileStore {
    private const val alias = "steady-profile-v1"
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile var current: Profile? = null
        private set
    @Volatile private var initialized = false
    @Volatile private var revision = 0L
    private fun file(ctx: Context) = AtomicFile(File(ctx.noBackupFilesDir, "aim.bin"))
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key() = store().getKey(alias,null) as? SecretKey
        ?: KeyGenerator.getInstance(KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, PURPOSE_ENCRYPT or PURPOSE_DECRYPT)
                .setBlockModes(BLOCK_MODE_GCM).setEncryptionPaddings(ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }

    fun load(ctx: Context, done: () -> Unit) {
        val app = ctx.applicationContext
        worker.execute {
            if (!initialized) {
                val token = revision
                val loaded = runCatching {
                    val bytes = file(app).readFully()
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128,bytes,0,12))
                    val data = cipher.doFinal(bytes,12,bytes.size-12)
                    ProfileCodec.decode(data)
                }.getOrNull()
                synchronized(this) { if (token == revision) current = loaded }
                initialized = true
            }
            app.mainExecutorCompat(done)
        }
    }

    // Calls originate on the UI thread. Apply feedback immediately and persist snapshots in order.
    @Synchronized fun adapt(ctx: Context, base: Profile, signal: Feedback, accepted: Boolean, done: (Boolean) -> Unit) {
        if (base !== current || !ctx.flag("learn") || ctx.flag("private")) return
        val next = base.learn(signal,accepted)
        current = next
        save(ctx,next,done)
    }

    @Synchronized fun save(ctx: Context, profile: Profile?, done: (Boolean) -> Unit) {
        val app = ctx.applicationContext
        val token = ++revision
        if (profile == null) current = null
        worker.execute {
            val success = runCatching {
                val dest = file(app)
                if (profile == null) {
                    current = null
                    dest.delete()
                    store().deleteEntry(alias)
                } else {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE,key())
                    val encrypted = cipher.iv + cipher.doFinal(ProfileCodec.encode(profile))
                    val stream = dest.startWrite()
                    try { stream.write(encrypted); dest.finishWrite(stream) }
                    catch (e: Exception) { dest.failWrite(stream); throw e }
                }
                synchronized(this) { if (token == revision) current = profile }
                initialized = true
            }.isSuccess
            app.mainExecutorCompat { done(success) }
        }
    }
    private fun Context.mainExecutorCompat(block: () -> Unit) {
        android.os.Handler(mainLooper).post(block)
    }
}
