package dev.steadytouch

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.text.InputType.*
import android.view.*
import android.view.inputmethod.*
import android.widget.*

object FieldPolicy {
    private val codes = Regex("otp|one[ _-]?time|pass(word|code)?|verification|verify|pin\\b|code|2fa|mfa|cvc|cvv|token|security|auth|secret|bank|upi|card|amount|payment|sms|dob|account|login|sign.in|खाता|कोड|ओटीपी")
    fun bypass(e: EditorInfo): Boolean {
        val type = e.inputType
        if (type and TYPE_MASK_CLASS != TYPE_CLASS_TEXT ||
            type and TYPE_MASK_VARIATION !in setOf(TYPE_TEXT_VARIATION_NORMAL, TYPE_TEXT_VARIATION_SHORT_MESSAGE,
                TYPE_TEXT_VARIATION_LONG_MESSAGE,TYPE_TEXT_VARIATION_FILTER,TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) ||
            type and TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
            e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return true
        return listOf(e.hintText,e.fieldName,e.label,e.privateImeOptions).any {
            it != null && codes.containsMatchIn(it.toString().lowercase())
        }
    }
}

class SteadyIME : InputMethodService() {
    private var decoder = Decoder(null)
    private var bypass = true
    private var fieldPrivate = true
    private var cursor = -1
    private var board: Board? = null
    private var strip: Button? = null
    private var privateButton: Button? = null
    private data class Recovery(val raw: String, val at: Int, val composition: Boolean)
    private var pending: Recovery? = null
    private var generation = 0
    private var paused = false
    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        val root = stack()
        root.setBackgroundColor(android.graphics.Color.parseColor("#E1E6F0"))
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            fun updatePadding(insets: WindowInsets?) {
                val nav = insets?.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
                root.setPadding(nav?.left ?: 0,0,nav?.right ?: 0,maxOf(dp(26),nav?.bottom ?: 0))
            }
            updatePadding(window.window?.decorView?.rootWindowInsets)
            root.setOnApplyWindowInsetsListener { _, insets ->
                updatePadding(insets)
                insets
            }
            root.post { updatePadding(root.rootWindowInsets) }
        }
        val controls = stack(true)
        controls.pad(4,2)
        strip = action("") { recover() }.also { controls.put(it,48,2f) }
        privateButton = action("Private") {
            prefs.edit().putBoolean("private",!flag("private")).apply()
            invalidateRecovery()
            refresh()
        }.also { controls.put(it,48,1f) }
        root.put(controls)
        board = Board(this, send = ::type).also { root.put(it) }
        refresh()
        return root
    }
    override fun onStartInput(info: EditorInfo, restarting: Boolean) {
        super.onStartInput(info,restarting)
        generation++
        paused = false
        pending = null
        cursor = if(info.initialSelStart == info.initialSelEnd) info.initialSelStart else -1
        fieldPrivate = FieldPolicy.bypass(info)
        refresh()
    }
    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info,restarting)
        setInputView(onCreateInputView())
        if(info.inputType and TYPE_MASK_CLASS in listOf(TYPE_CLASS_NUMBER,TYPE_CLASS_PHONE,TYPE_CLASS_DATETIME))
            board?.numeric()
        val session = generation
        ProfileStore.load(this) { if (session == generation && pending==null) refresh() }
    }
    private fun refresh() {
        bypass = fieldPrivate || flag("private") || resources.configuration.orientation != Configuration.ORIENTATION_PORTRAIT
        board?.literal = bypass
        decoder = Decoder(if(bypass || paused) null else ProfileStore.current,options())
        privateButton?.text = if(flag("private")) "Private on" else "Private"
        status()
    }
    private fun status() {
        strip?.text = when {
            bypass -> "Literal typing"
            paused -> "Assistance paused"
            ProfileStore.current==null -> "SteadyTouch"
            options().strength == 0 || (!options().aim && !options().repeats) -> "Literal typing"
            !options().aim -> "Rhythm"
            !options().repeats || ProfileStore.current?.window==0L -> "Aim"
            else -> "Aim & rhythm"
        }
        strip?.isEnabled = false
    }
    private fun invalidateRecovery() {
        if(pending?.composition == true) currentInputConnection?.finishComposingText()
        pending = null
        status()
    }
    private fun recover() {
        val p = pending ?: return
        val ic = currentInputConnection ?: return
        if(cursor == p.at) ic.commitText(p.raw,1)
        invalidateRecovery()
        // Avoid repeating the same intervention during the rest of this editor session.
        paused = true
        refresh()
    }
    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
                                   candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd)
        val next = if(newSelStart == newSelEnd) newSelStart else -1
        if(next != cursor) decoder.clear()
        cursor = next
        pending?.let {
            if(next != it.at || (it.composition && (candidatesStart != next-1 || candidatesEnd != next)))
                invalidateRecovery()
        }
    }
    private fun type(value: String, tap: Tap?) {
        val ic = currentInputConnection ?: return
        invalidateRecovery()
        if (tap == null || bypass || cursor < 0) decoder.clear()
        when (value) {
            "shift","layout" -> return
            "Switch" -> getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            "⌫" -> {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                cursor = -1
            }
            "↵" -> {
                if(!sendDefaultEditorAction(true)) ic.commitText("\n",1)
                cursor = -1
            }
            else -> {
                val raw = if(value=="space") " " else value
                val result = if (tap==null || bypass || cursor<0 || ProfileStore.current==null) null else decoder.decide(tap)
                when(result) {
                    is Decision.Replace -> {
                        val proposed = if(raw.first().isUpperCase()) result.key.uppercase() else result.key.toString()
                        if(ic.setComposingText(proposed,1)) {
                            cursor++
                            pending = Recovery(raw,cursor,true)
                            strip?.text = "$raw → $proposed    Undo"
                        } else ic.commitText(raw,1)
                    }
                    Decision.Suppress -> {
                        pending = Recovery(raw,cursor,false)
                        strip?.text = "Restore $raw"
                    }
                    else -> {
                        if(ic.commitText(raw,1) && cursor>=0) cursor += raw.length
                    }
                }
                strip?.isEnabled = pending!=null
            }
        }
    }
    override fun onFinishInputView(finishingInput: Boolean) {
        generation++
        invalidateRecovery()
        decoder.clear()
        super.onFinishInputView(finishingInput)
    }
    override fun onFinishInput() {
        generation++
        pending=null
        decoder.clear()
        super.onFinishInput()
    }
}
