package dev.steadytouch

import android.content.Context
import android.security.keystore.*
import android.util.Base64
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import android.os.Handler
import android.os.Looper

/** Only explicit entries from Settings. Never learn phrases from an editor. */
object Shortcuts {
    private const val alias="steady-shortcuts-1"
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    @Volatile var items=listOf<String>()
        private set
    @Volatile private var ready=false
    private fun key():java.security.Key {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(alias,null) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    fun load(ctx:Context,done:()->Unit={}) {
        val app=ctx.applicationContext
        worker.execute {
            if(!ready) {
                items=runCatching {
                    val bytes=Base64.decode(app.prefs.getString("phrases",""),Base64.NO_WRAP)
                    if(bytes.size<28) emptyList() else {
                        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
                        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
                        String(cipher.doFinal(bytes,12,bytes.size-12)).split('\n')
                    }
                }.getOrDefault(emptyList())
                ready=true
            }
            main.post { done() }
        }
    }
    fun save(ctx:Context,next:List<String>,done:(Boolean)->Unit) {
        val app=ctx.applicationContext
        worker.execute {
            val ok=runCatching {
                val edit=app.prefs.edit()
                if(next.isEmpty()) edit.remove("phrases")
                else {
                    val c=Cipher.getInstance("AES/GCM/NoPadding")
                    c.init(Cipher.ENCRYPT_MODE,key())
                    edit.putString("phrases",Base64.encodeToString(c.iv+c.doFinal(next.joinToString("\n").toByteArray()),Base64.NO_WRAP))
                }
                check(edit.commit())
                items=next; ready=true
            }.isSuccess
            main.post { done(ok) }
        }
    }
}
