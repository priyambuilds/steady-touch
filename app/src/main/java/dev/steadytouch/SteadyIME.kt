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
    private var decoder = IntentEngine(null)
    private var base: Profile? = null
    private var suggestion: String? = null
    private val word=WordBuffer()
    private var ownsWord=false
    private var composingStart=-1
    private fun finishWord(allowNext:Boolean=false) {
        if(ownsWord) currentInputConnection?.finishComposingText()
        word.reset(allowNext)
        ownsWord=false
        composingStart=-1
    }
    private var phraseButton:Button?=null
    private var phrase:String?=null
    private var checkTicket=0
    private fun checkWords() {
        if(!ownsWord || bypass || !visible || flag("private")) return
        val text=word.text
        val id=++checkTicket
        val start=composingStart
        val session=generation
        strip?.text="Checking…"
        strip?.isEnabled=false
        LocalRanker.check(this,text,word.evidence()) { response ->
            if(session==generation && id==checkTicket && ownsWord && visible && !bypass &&
                !flag("private") && text==word.text && start==composingStart && cursor==start+text.length) {
                status()
                phrase=response.proposed
                if(phrase==null) strip?.text="Kept your text"
                else {
                    phraseButton?.text="Use $phrase"
                    phraseButton?.visibility=View.VISIBLE
                    strip?.visibility=View.GONE
                }
            }
        }
    }
    private fun offerPhrase() {
        if(!ownsWord || bypass || word.text.endsWith(" ")) return
        val pair=Language.completion(word.text,Shortcuts.items) ?: PhraseRescue.suggest(word.text).firstOrNull()
        if(pending==null && ' ' in word.text && word.text.substringAfterLast(' ').length>=2 &&
            word.text.all { it==' ' || it in 'a'..'z' }) {
            strip?.text="Check"
            strip?.isEnabled=true
        }
        val last=word.text.substringAfterLast(' ')
        val choice=pair ?: OfflineWords.model?.suggestion(last) ?: return
        phrase=pair ?: word.text.dropLast(last.length)+choice
        phraseButton?.text="Use $choice"
        phraseButton?.visibility=View.VISIBLE
        strip?.visibility=if(pending==null && strip?.isEnabled!=true) View.GONE else View.VISIBLE
        confirm?.visibility=View.GONE
    }
    private fun applyPhrase() {
        val next=phrase ?: return
        val ic=currentInputConnection ?: return
        val raw=word.text
        if(!visible || bypass || !ownsWord || cursor!=composingStart+raw.length) return
        val replacement=next+if(raw.endsWith(" ")) " " else ""
        if(!ic.setComposingText(replacement,1)) return
        cursor=composingStart+replacement.length
        pending=Recovery(raw,cursor,true)
        suggestion=null
        ownsWord=false
        word.reset(replacement.endsWith(" "))
        decoder.clear()
        status()
        val saved=next.length-raw.length-1
        strip?.text=if(next.startsWith(raw) && saved>0) "Undo · $saved taps saved" else if(' ' in raw) "Undo phrase" else "Undo word"
        strip?.isEnabled=true
    }
    private var confirm: Button? = null
    private var visible = false
    private val motion by lazy { LiveMotion(this) }
    private var bypass = true
    private var fieldPrivate = true
    private var cursor = -1
    private var board: Board? = null
    private var strip: Button? = null
    private var privateButton: Button? = null
    private data class Recovery(val raw: String, val at: Int, val composition: Boolean)
    private var pending: Recovery? = null
    private var generation = 0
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
        phraseButton=action("") { applyPhrase() }.also {
            it.textSize=15f
            controls.put(it,54,2.65f)
        }
        strip = action("") {
            if(pending==null) checkWords()
            else if(suggestion!=null) chooseNeighbor()
            else resolve(false)
        }.also { controls.put(it,54,2.25f) }
        confirm = action("Confirm") { resolve(true) }.also {
            it.visibility = View.GONE
            it.textSize = 14f
            controls.put(it,48,1.3f)
        }
        privateButton = action("Private") {
            finishWord()
            prefs.edit().putBoolean("private",!flag("private")).apply()
            invalidateRecovery()
            refresh()
        }.also { controls.put(it,48,1f) }
        root.put(controls)
        board = Board(this, send = ::type).also { it.posture={ motion.posture() }; root.put(it) }
        refresh()
        return root
    }
    override fun onStartInput(info: EditorInfo, restarting: Boolean) {
        super.onStartInput(info,restarting)
        generation++
        visible = false
        pending = null
        suggestion = null
        cursor = if(info.initialSelStart == info.initialSelEnd) info.initialSelStart else -1
        ownsWord=false
        composingStart=-1
        word.reset(cursor==0)
        fieldPrivate = FieldPolicy.bypass(info)
        if(!fieldPrivate && !flag("private")) { OfflineWords.load(this); Shortcuts.load(this) }
        refresh()
    }
    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info,restarting)
        visible = true
        setInputView(onCreateInputView())
        if(info.inputType and TYPE_MASK_CLASS in listOf(TYPE_CLASS_NUMBER,TYPE_CLASS_PHONE,TYPE_CLASS_DATETIME))
            board?.numeric()
        val session = generation
        ProfileStore.load(this) { if (session == generation && pending==null) refresh() }
    }
    private fun refresh() {
        bypass = fieldPrivate || flag("private") || resources.configuration.orientation != Configuration.ORIENTATION_PORTRAIT
        board?.literal = bypass
        base = if (bypass) null else ProfileStore.current
        val opts = options()
        val activeProfile = if (bypass) null else base?.ready() ?: starter
        val effective = if (flag("learn")) activeProfile else activeProfile?.copy(learning = Learning())
        decoder = IntentEngine(effective,opts)
        motion.enable(visible && base != null && flag("motion") && opts.strength > 0 &&
            (opts.aim || opts.repeats))
        privateButton?.text = if(flag("private")) "Turn on help" else "Private"
        privateButton?.visibility = if(fieldPrivate) View.GONE else View.VISIBLE
        status()
    }
    private fun status() {
        checkTicket++
        phrase=null
        phraseButton?.visibility=View.GONE
        strip?.visibility=View.VISIBLE
        strip?.text = when {
            fieldPrivate -> "Private field · help off"
            flag("private") -> "Private mode · help off"
            bypass -> "Help off in landscape"

            options().strength == 0 || (!options().aim && !options().repeats) -> "Literal typing"
            !options().aim -> "Repeat protection"
            !options().repeats -> "Aim assistance"
            else -> "SteadyTouch on"
        }
        strip?.isEnabled = false
        confirm?.visibility = View.GONE
    }
    private fun invalidateRecovery() {
        if(!ownsWord && pending?.composition == true) currentInputConnection?.finishComposingText()
        suggestion = null
        pending = null
        status()
    }
    private fun chooseNeighbor() {
        val next=suggestion ?: return
        val p=pending ?: return
        val ic=currentInputConnection ?: return
        if (visible && !bypass && cursor==p.at && ic.setComposingText(next,1)) {
            if (ownsWord) {
                word.reset(false)
                ownsWord=false
            }
            suggestion=null
            status()
            strip?.isEnabled=true
            decoder.clear()
            cursor=composingStart+next.length
            pending=p.copy(at=cursor)
            strip?.text=if(next.endsWith(" ")) "Undo phrase" else "Undo ${next.last()}"
        } else invalidateRecovery()
    }
    private fun resolve(accepted: Boolean) {
        val p = pending ?: return
        val ic = currentInputConnection ?: return
        val signal = decoder.feedback
        val snapshot = base
        if (cursor != p.at || bypass || !visible) {
            invalidateRecovery()
            return
        }
        val applied = if (accepted) !p.composition || ic.finishComposingText()
                      else ic.commitText(p.raw,1)
        if (ownsWord) {
            if (accepted && !p.composition) ic.finishComposingText()
            word.reset(p.raw.endsWith(" "))
            ownsWord=false
        }
        pending = null
        if (!applied && p.composition) ic.finishComposingText()
        if (applied && signal != null && snapshot != null && flag("learn")) {
            ProfileStore.adapt(this,snapshot,signal,accepted) { ok ->
                if (!ok) Toast.makeText(applicationContext,"Learning kept for this session only",Toast.LENGTH_SHORT).show()
            }
        }
        refresh()
    }
    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
                                   candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd)
        val next = if(newSelStart == newSelEnd) newSelStart else -1
        if(next != cursor) decoder.clear()
        if(ownsWord && (next!=cursor || candidatesStart!=composingStart || candidatesEnd!=next)) {
            finishWord()
            pending=null
            suggestion=null
            status()
        }
        cursor = next
        pending?.let {
            if(next != it.at || (it.composition && (candidatesStart != composingStart || candidatesEnd != next)))
                invalidateRecovery()
        }
    }
    private fun type(value: String, tap: Tap?) {
        val ic = currentInputConnection ?: return
        if(value=="⌫" && pending?.composition==true && suggestion==null && cursor==pending?.at &&
            !bypass && visible) {
            resolve(false)
            return
        }
        invalidateRecovery()
        if(value=="space" && !bypass && cursor>=0) decoder.boundary()
        else if (tap == null || bypass || cursor < 0) decoder.clear()
        if (value=="space" && ownsWord) {
            val typed=word.text
            val last=typed.substringAfterLast(' ')
            val replacement=OfflineWords.model?.correction(last)?.let { typed.dropLast(last.length)+it }
            if (replacement!=null && !bypass && cursor==composingStart+typed.length &&
                ic.setComposingText("$replacement ",1)) {
                cursor=composingStart+replacement.length+1
                pending=Recovery("$typed ",cursor,true)
                strip?.text="${replacement.substringAfterLast(' ')}   ·   Undo"
                strip?.isEnabled=true
                word.reset(true)
                ownsWord=false
                return
            }
        }
        val boundary=ownsWord && value=="space" && word.text.isNotEmpty() &&
            (' ' !in word.text || (!word.text.endsWith(" ") && PhraseRescue.suggest(word.text).isNotEmpty()))
        val compose = !bypass && cursor>=0 && word.eligible &&
            (boundary || (ownsWord && value==".") || (tap!=null && value.length==1 && value.first() in 'a'..'z')) && options().aim &&
            options().strength>0 && flag("words",true)
        if(!compose) finishWord(value=="space" || value=="↵")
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
                if (!bypass && base !== ProfileStore.current) refresh()
                val risk = motion.risk()
                val result = if (tap==null || bypass || cursor<0) null
                             else decoder.decide(tap,risk ?: 0.0,
                                 if(compose) OfflineWords.model?.likelyDouble(word.text,tap.key) else null,
                                 if(compose && ownsWord) word.text else null,if(compose) OfflineWords.model else null)
                board?.ignored=result is Decision.Suppress
                if(compose) {
                    val prefix=word.text
                    if (!ownsWord) composingStart=cursor
                    val change=decoder.revision
                    if(change!=null && ownsWord && prefix.endsWith(change.from)) {
                        val revised=prefix.dropLast(change.from.length)+change.to
                        if(ic.setComposingText(revised,1)) {
                            word.reset()
                            revised.forEach(word::append)
                            cursor=composingStart+revised.length
                            pending=Recovery(prefix+raw,cursor,true)
                            strip?.text="Grouped taps · Undo"
                        } else {
                            finishWord()
                            decoder.clear()
                            if(ic.commitText(raw,1)) cursor++
                        }
                    } else if (result is Decision.Suppress && ownsWord) {
                        pending=Recovery(prefix+raw,cursor,false)
                        strip?.text="Restore $raw"
                    } else {
                        val letter=if(result is Decision.Replace) result.key else raw.first()
                        if(boundary && ' ' in prefix) {
                            if(ic.setComposingText("$prefix ",1)) {
                                cursor++
                                val choice=PhraseRescue.suggest(prefix).first()
                                pending=Recovery("$prefix ",cursor,true)
                                suggestion="$choice "
                                strip?.text="Use $choice"
                                strip?.isEnabled=true
                                word.reset()
                                ownsWord=false
                                return
                            }
                        }
                        word.append(letter,tap?.at(1))
                        if(word.eligible && ic.setComposingText(word.text,1)) {
                            ownsWord=true
                            cursor++
                            val candidate=decoder.alternative
                            if(result is Decision.Replace) {
                                pending=Recovery(prefix+raw,cursor,true)
                                strip?.text="$raw → $letter    Undo"
                            } else if(candidate!=null) {
                                pending=Recovery(prefix+raw,cursor,true)
                                suggestion=prefix+candidate
                                strip?.text="Meant $candidate?"
                            }
                        } else {
                            finishWord()
                            if(ic.commitText(raw,1)) cursor++
                        }
                    }
                } else when(result) {
                    is Decision.Replace -> {
                        val proposed = if(raw.first().isUpperCase()) result.key.uppercase() else result.key.toString()
                        if(ic.setComposingText(proposed,1)) {
                            composingStart=cursor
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
                        val candidate = if(result is Decision.Keep) decoder.alternative else null
                        if(candidate != null && ic.setComposingText(raw,1)) {
                            composingStart=cursor
                            cursor++
                            pending=Recovery(raw,cursor,true)
                            suggestion=if(raw.first().isUpperCase()) candidate.uppercase() else candidate.toString()
                            strip?.text="Meant $suggestion?"
                        } else if(ic.commitText(raw,1) && cursor>=0) cursor += raw.length
                    }
                }
                strip?.isEnabled = pending!=null
                if (pending != null && base != null && decoder.feedback != null && flag("learn")) confirm?.visibility = View.VISIBLE
                offerPhrase()
                if (pending == null && risk != null && risk >= .8) strip?.text = "Motion · literal"
            }
        }
    }
    override fun onFinishInputView(finishingInput: Boolean) {
        generation++
        visible = false
        motion.enable(false)
        finishWord()
        invalidateRecovery()
        decoder.clear()
        super.onFinishInputView(finishingInput)
    }
    override fun onWindowHidden() {
        visible = false
        motion.enable(false)
        finishWord()
        invalidateRecovery()
        decoder.clear()
        super.onWindowHidden()
    }

    override fun onDestroy() {
        motion.enable(false)
        super.onDestroy()
    }

    override fun onFinishInput() {
        generation++
        visible = false
        motion.enable(false)
        word.reset(false)
        ownsWord=false
        pending=null
        suggestion=null
        decoder.clear()
        super.onFinishInput()
    }
}
