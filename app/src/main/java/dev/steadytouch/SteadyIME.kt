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

internal object DraftMetrics{
    var active:PracticeStats?=null
}

class SteadyIME : InputMethodService() {
    private val vocabulary=SessionVocabulary()
    private fun phrases()=if(!bypass && flag("learn"))Shortcuts.items+vocabulary.entries() else Shortcuts.items
    private val review by lazy { PauseReview(this,::phrases) }
    private var confirmedEnd=-1
    private val writes=ImeConfirmations()
    private val ui=android.os.Handler(android.os.Looper.getMainLooper())
    // Only releases that arrive between acknowledgements can be held. The host must
    // still own the exact same composition when its latest update arrives.
    private val held=ArrayDeque<Pair<String,Tap?>>()
    private val expiry=Runnable{
        abandonUnconfirmed()
        drainReleases()
    }
    private fun drainReleases(){
        if(held.isEmpty())return
        if(!visible || !isInputViewShown || bypass || flag("private") ||
            currentInputEditorInfo?.let(FieldPolicy::bypass)!=false){
            held.clear()
            return
        }
        while(held.isNotEmpty()){
            val (value,tap)=held.removeFirst()
            dispatchConfirmed(value,tap)
        }
    }
    private fun clearWrites(){
        ui.removeCallbacks(expiry)
        writes.reset()
    }
    private fun abandonUnconfirmed(){
        if(!writes.uncertain)return
        // No further edit, review or recovery can use the disputed range.
        finishWord()
        corrections.clear()
        pending=null
        cursor=-1
        status()
    }
    private var decoder = TypingEngine(null)
    private var base: Profile? = null
    private val changes=ReviewHistory()
    private val earlierEdit=EarlierEdit()
    private val corrections=CorrectionHistory()
    private val word=WordBuffer(sentence=true)
    private val sentenceCase=SentenceCase()
    private fun rendered(s:String)=sentenceCase.render(s)
    private val landscape get()=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
    private var ownsWord=false
    private var composingStart=-1
    private fun finishWord(allowNext:Boolean=false) {
        earlierEdit.clear()
        changes.clear()
        lastSpace=-1000L
        clearWrites()
        review.clear()
        confirmedEnd=-1
        sentenceCase.clear()
        if(ownsWord) currentInputConnection?.finishComposingText()
        if(ownsWord) decoder.clear()
        word.reset(allowNext)
        ownsWord=false
        composingStart=-1
    }
    private var visible = false
    private val motion by lazy { LiveMotion(this) }
    private var bypass = true
    private var fieldPrivate = true
    private var cursor = -1
    private var board: Board? = null
    private var tools: SilkTools? = null
    private var opener:View?=null
    private var resize:View?=null
    private fun clearSurface(){
        earlierEdit.clear()
        changes.clear()
        DraftMetrics.active=null
        lastSpace=-1000L
        vocabulary.clear()
        resetSelection()
        held.clear()
        tools?.close()
        board?.resetContact()
    }
    private var autoCase=false
    private var sentenceStart=false
    private var lastSpace=-1000L
    private var strip: Button? = null
    private var selectionAnchor=-1
    private var selectionEnd=-1
    private var awaitingSelection=false
    private val selectionExpiry=Runnable{awaitingSelection=false}
    private fun resetSelection(){
        ui.removeCallbacks(selectionExpiry)
        selectionAnchor=-1
        selectionEnd=-1
        awaitingSelection=false
    }
    private var expectedPosition=-1
    private fun moveCursor(dx:Int,dy:Int,select:Boolean){
        if(bypass || !visible || !isInputViewShown || writes.uncertain || flag("private") ||
            currentInputEditorInfo?.let(FieldPolicy::bypass)!=false)return
        val ic=currentInputConnection ?: return
        if(select && selectionAnchor<0 && cursor>=0){
            selectionAnchor=cursor
            selectionEnd=cursor
        }
        if(cursor>=0)expectedPosition=cursor
        if(expectedPosition==0 && (dx<0 || dy<0))return
        if(expectedPosition>=0)expectedPosition=if(dy!=0)-1 else expectedPosition+dx
        finishWord()
        invalidateRecovery()
        decoder.clear()
        corrections.clear()
        cursor=-1
        val code=when {
            dx<0 -> KeyEvent.KEYCODE_DPAD_LEFT
            dx>0 -> KeyEvent.KEYCODE_DPAD_RIGHT
            dy<0 -> KeyEvent.KEYCODE_DPAD_UP
            else -> KeyEvent.KEYCODE_DPAD_DOWN
        }
        if(select){
            if(selectionAnchor<0 || selectionEnd<0)return
            // Let the editor find the next grapheme. Extend to its reported destination,
            // never guess a UTF-16 boundary or fetch adjacent text.
            if(selectionEnd!=selectionAnchor)ic.setSelection(selectionEnd,selectionEnd)
            awaitingSelection=true
            ui.removeCallbacks(selectionExpiry)
            ui.postDelayed(selectionExpiry,220)
        }else resetSelection()
        sendDownUpKeyEvents(code)
    }
    private var recoveryState=-1
    private fun updateRecoveryStyle(){
        val state=if(strip?.isEnabled==true)if(strip?.text=="Restore")2 else 1 else 0
        if(state==recoveryState)return
        recoveryState=state
        val button=strip ?: return
        val restore=button.text=="Restore"
        button.background=android.graphics.drawable.InsetDrawable(
            round(if(!button.isEnabled)"#00000000" else if(restore)yellow else silk.accent,22),dp(3),dp(5),dp(3),dp(5))
        button.setTextColor(android.graphics.Color.parseColor(if(button.isEnabled)ink else silk.text))
        if(button.isEnabled && flag("recoveryFeedback") && flag("haptic",true))
            button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private var privateButton: ImageButton? = null
    private data class Recovery(val raw: String, val at: Int, val composition: Boolean, val spelling:Boolean=false,val kinds:Set<RepairKind> = emptySet())
    private var pending: Recovery? = null
    private var generation = 0
    override fun onCreate() {
        super.onCreate()
        kotlin.concurrent.thread(isDaemon=true) { V3Models.bundled }
    }
    override fun onEvaluateFullscreenMode() = false

    private var floating:View?=null
    private var shortcut:ImageButton?=null
    private fun updateShortcut(){
        val pin=if(bypass)"Keyboards" else pin()
        shortcut?.contentDescription=pin
        shortcut?.setImageResource(pinnedTools[pin] ?: R.drawable.silk_keyboard_regular)
    }
    override fun onComputeInsets(outInsets:Insets){
        super.onComputeInsets(outInsets)
        val panel=floating ?: return
        if(!panel.isAttachedToWindow || panel.width<=0)return
        val location=IntArray(2)
        panel.getLocationInWindow(location)
        outInsets.touchableInsets=Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(location[0],location[1],location[0]+panel.width,location[1]+panel.height)
    }
    override fun onCreateInputView(): View {
        clearSurface()
        val root = stack()
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            fun updatePadding(insets: WindowInsets?) {
                val nav = insets?.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
                root.setPadding(nav?.left ?: 0,0,nav?.right ?: 0,maxOf(dp(34),nav?.bottom ?: 0))
            }
            updatePadding(window.window?.decorView?.rootWindowInsets)
            root.setOnApplyWindowInsetsListener { _, insets ->
                updatePadding(insets)
                insets
            }
            root.post { updatePadding(root.rootWindowInsets) }
        }
        val host=SilkHost(this)
        val grip=FloatGrip(this,host)
        val content=stack()
        host.addView(content,-1,-2)
        root.put(host)
        val controls = stack(true).apply{pad(10,0)}
        val button=dp(if(landscape)42 else 48)
        fun addTool(id:Int,name:String,click:()->Unit)=silkButton(id,name,false,click).also{
            controls.addView(it,button,button)
        }
        opener=addTool(R.drawable.silk_squares_four_fill,"Keyboard tools"){tools?.show()}
        strip=action("") { resolve(false) }.also {
            it.background=round("#00000000")
            it.pad(2,0)
            it.typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
            it.maxLines=2
            it.setAutoSizeTextTypeUniformWithConfiguration(11,15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            it.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
            controls.put(it,if(landscape)42 else 50,1f)
        }
        privateButton=addTool(R.drawable.silk_shield_check_regular,"Turn on private mode"){
            clearSurface()
            finishWord()
            prefs.edit().putBoolean("private",!flag("private")).apply()
            invalidateRecovery()
            refresh()
        }
        val favorite=addTool(R.drawable.silk_keyboard_regular,"Switch keyboard"){
            val pinned=pin()
            if(bypass || pinned=="Keyboards")getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            else tools?.show(pinned)
        }
        resize=addTool(R.drawable.silk_arrows_out_line_vertical_bold,"Resize keyboard"){tools?.show("Resize")}
        shortcut=favorite
        val numbers=stack(true)
        val keys=Board(this,editor=true,send=::type)
        fun restyle(){
            updateShortcut()
            val movable=prefs.getInt("dock",0)==2 && !landscape
            grip.configure(movable)
            floating=if(movable)host else null
            numbers.removeAllViews()
            numbers.visibility=if(flag("numberRow") && !landscape && !fieldPrivate)View.VISIBLE else View.GONE
            if(numbers.visibility==View.VISIBLE)for(n in "1234567890"){
                val digit=SilkKey(this,n.toString())
                digit.bind(false,false,19,silk,false,0,"")
                digit.contentDescription=n.toString()
                digit.setOnClickListener{if(board===keys && visible && !keys.touching)type(n.toString(),null)}
                numbers.put(digit,46,1f)
            }
            val palette=silk
            if(android.os.Build.VERSION.SDK_INT>=30){
                val light=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                window.window?.insetsController?.setSystemBarsAppearance(if(palette==SilkStyle.DUSK)0 else light,light)
            }
            host.background=if(movable)round(palette.base,26) else null
            host.clipToOutline=movable
            root.background=if(movable)null else round(palette.base,35).apply{
                val r=dp(35).toFloat()
                cornerRadii=floatArrayOf(r,r,r,r,0f,0f,0f,0f)
            }
            for(i in 0 until controls.childCount){
                val icon=controls.getChildAt(i) as? ImageButton ?: continue
                val primary=icon===opener
                icon.background=android.graphics.drawable.InsetDrawable(
                    round(when(icon){opener->palette.accent;resize->palette.key;else->"#00000000"},32),dp(4))
                icon.pad(if(landscape)10 else 13)
                icon.setColorFilter(android.graphics.Color.parseColor(if(primary)ink else palette.muted))
            }
            recoveryState=-1
            updateRecoveryStyle()
        }
        restyle()
        content.put(grip,40)
        content.put(controls,if(landscape)48 else 64)
        content.put(numbers)
        board=keys
        keys.onContact={resetSelection();review.interrupt()}
        keys.actionLabel=currentInputEditorInfo?.let { info ->
            if(info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) "" else
            when(info.imeOptions and EditorInfo.IME_MASK_ACTION){
                EditorInfo.IME_ACTION_SEARCH -> "Search"
                EditorInfo.IME_ACTION_NEXT -> "Next"
                EditorInfo.IME_ACTION_DONE -> "Done"
                EditorInfo.IME_ACTION_GO -> "Go"
                EditorInfo.IME_ACTION_SEND -> "Send"
                EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
                else -> ""
            }
        } ?: ""
        keys.posture={motion.posture()}
        content.put(keys)
        host.positionBoard(keys,keyboardFit)
        fun allowed()=board===keys && !writes.uncertain && visible && isInputViewShown &&
            !bypass && !flag("private") && currentInputEditorInfo?.let(FieldPolicy::bypass)==false
        keys.onPalette={if(allowed())tools?.characters(it)}
        keys.canRepeat={allowed() && pending==null && cursor>0}
        keys.onMove=::moveCursor
        tools=SilkTools(this,host,content,keys,review::interrupt,{text->
            if(allowed()){
                resetSelection();finishWord();invalidateRecovery()
                if(currentInputConnection?.commitText(text,1)==true && cursor>=0)cursor+=text.length
                decoder.clear()
            }
        },{command->
            if(allowed()){
                finishWord()
                invalidateRecovery()
                decoder.clear()
                corrections.clear()
                cursor=-1
                resetSelection()
                when(command){
                    android.R.id.selectAll,android.R.id.copy,android.R.id.cut,android.R.id.paste ->
                        if(currentInputConnection?.performContextMenuAction(command)!=true)
                            Toast.makeText(this,"Unavailable in this field",Toast.LENGTH_SHORT).show()
                    else -> sendDownUpKeyEvents(command)
                }
            }
        },::restyle,::moveCursor,{name->
            if(allowed())sendSticker(name)
        },::allowed)
        refresh()
        return root
    }
    override fun onStartInput(info: EditorInfo, restarting: Boolean) {
        clearSurface()
        clearWrites()
        super.onStartInput(info,restarting)
        generation++
        visible = false
        pending = null
        expectedPosition=-1
        cursor = if(info.initialSelStart == info.initialSelEnd) info.initialSelStart else -1
        ownsWord=false
        composingStart=-1
        sentenceCase.clear()
        word.reset(cursor>=0)
        fieldPrivate = FieldPolicy.bypass(info)
        if(!fieldPrivate && !flag("private")) { OfflineWords.load(this); Shortcuts.load(this) }
        refresh()
    }
    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info,restarting)
        visible = true
        setInputView(onCreateInputView())
        autoCase=info.inputType and TYPE_TEXT_FLAG_CAP_SENTENCES!=0 && !bypass
        sentenceStart=autoCase && (cursor==0 || info.initialCapsMode and TYPE_TEXT_FLAG_CAP_SENTENCES!=0)
        if(sentenceStart && flag("autoCaps",true))board?.autoShift(true)
        val pads=flag("smartPads",true)
        val layout=FieldLayout.forType(info.inputType,info.hintText?.toString().orEmpty(),pads)
        board?.configure(layout,!pads && info.inputType and TYPE_MASK_CLASS in
            listOf(TYPE_CLASS_NUMBER,TYPE_CLASS_PHONE,TYPE_CLASS_DATETIME))
        if(!bypass && info.packageName==packageName && info.privateImeOptions=="dev.steadytouch.draft" &&
            applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0)DraftMetrics.active=PracticeStats()
        val session = generation
        ProfileStore.load(this) { if (session == generation && pending==null) refresh() }
    }
    private fun refresh() {
        review.clear()
        confirmedEnd=-1
        corrections.clear()
        bypass = fieldPrivate || flag("private")
        if(!flag("learn"))vocabulary.clear()
        if(bypass)clearSurface()
        board?.literal = bypass
        updateShortcut()
        opener?.visibility=if(bypass)View.GONE else View.VISIBLE
        resize?.visibility=if(bypass)View.GONE else View.VISIBLE
        base = if (bypass || landscape) null else ProfileStore.current
        val opts = options()
        board?.gestureFit=GestureFit.from(base.takeIf { flag("adaptiveGestures",true) })
        val activeProfile = if (bypass) null else base?.ready() ?: starter
        val effective = if (flag("learn")) activeProfile else activeProfile?.copy(learning = Learning())
        review.configure(effective)
        decoder = TypingEngine(effective,opts,verifier=if(bypass) null else LocalRanker.verifier(this,stats=DraftMetrics.active),phrases=::phrases)
        motion.enable(visible && base != null && flag("motion") && opts.strength > 0 &&
            (opts.aim || opts.repeats))
        privateButton?.contentDescription = if(flag("private")) "Turn on help" else "Turn on private mode"
        privateButton?.isSelected=flag("private")
        privateButton?.background=android.graphics.drawable.InsetDrawable(
            round(if(flag("private"))silk.key else "#00000000",32),dp(4))
        privateButton?.pad(if(landscape)10 else 13)
        privateButton?.visibility = if(fieldPrivate) View.GONE else View.VISIBLE
        status()
    }
    private fun status() {
        val label = when {
            fieldPrivate -> "Private field · help off"
            flag("private") -> "Private · tap shield to exit"
            landscape -> "Standard profile · landscape"

            options().strength == 0 || (!options().aim && !options().repeats) -> "Literal typing"
            !options().aim -> "Repeat protection"
            !options().repeats -> "Aim assistance"
            else -> "SteadyTouch on"
        }
        if(strip?.text!=label)strip?.text=label
        strip?.isEnabled = false
        updateRecoveryStyle()
    }
    private fun invalidateRecovery() {
        if(!ownsWord && pending?.composition == true) currentInputConnection?.finishComposingText()
        pending = null
        status()
    }
    private fun resolve(accepted: Boolean) {
        if(writes.uncertain)return
        clearWrites()
        val p = pending ?: return
        val ic = currentInputConnection ?: return
        val signal = if(p.spelling) null else decoder.feedback
        val snapshot = base
        if (cursor != p.at || bypass || !visible) {
            invalidateRecovery()
            return
        }
        if(flag("haptic",true)) strip?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        earlierEdit.clear()
        val prior=word.text
        val retain=ownsWord && !accepted && Composition.supported(p.raw)
        val applied=when {
            retain -> ic.setComposingText(rendered(p.raw),1)
            accepted -> !p.composition || ic.finishComposingText()
            else -> ic.commitText(if(ownsWord) rendered(p.raw) else p.raw,1)
        }
        if(retain && applied) {
            if(p.spelling && flag("learn"))vocabulary.rejected(p.raw,word.text)
            word.replace(p.raw)
            sentenceStart=sentenceCase.atStart(p.raw)
            if(autoCase && flag("autoCaps",true))board?.autoShift(sentenceStart)
            cursor=composingStart+p.raw.length
        } else if(ownsWord) {
            if(!p.composition && (accepted || !applied)) ic.finishComposingText()
            word.reset(p.raw.endsWith(" "))
            ownsWord=false
        }
        pending = null
        if(!ownsWord) sentenceCase.clear()
        if (!applied && p.composition) ic.finishComposingText()
        if(applied && !accepted && snapshot!=null && p.kinds.isNotEmpty()) {
            ProfileStore.rejectRepair(this,snapshot,p.kinds)
        }
        if (applied && signal != null && snapshot != null && flag("learn")) {
            ProfileStore.adapt(this,snapshot,signal,accepted) { ok ->
                if (!ok) Toast.makeText(applicationContext,"Learning kept for this session only",Toast.LENGTH_SHORT).show()
            }
        }
        refresh()
        if(retain && applied && p.spelling) {
            changes.restored(prior,p.raw)?.let{
                pending=Recovery(it,cursor,true,true)
                strip?.text="Undo";strip?.isEnabled=true;updateRecoveryStyle()
            }
            decoder.reject(p.raw)
            review.clear(true)
        }
    }
    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
                                   candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd)
        if(awaitingSelection && visible && !bypass && tools?.open==true && newSelEnd>=0 &&
            newSelStart==newSelEnd && newSelEnd!=selectionEnd && selectionAnchor>=0){
            awaitingSelection=false
            ui.removeCallbacks(selectionExpiry)
            selectionEnd=newSelEnd
            currentInputConnection?.setSelection(selectionAnchor,newSelEnd)
        }else if(!awaitingSelection && (newSelStart!=selectionAnchor || newSelEnd!=selectionEnd)){
            resetSelection()
        }
        val next = if(newSelStart == newSelEnd) newSelStart else -1
        val hadIntermediate=writes.uncertain
        if(ownsWord && writes.intermediate(composingStart,cursor,next,candidatesStart,candidatesEnd)){
            confirmedEnd=-1
            // Bound the entire catch-up window, including coalesced confirmations.
            if(!hadIntermediate)ui.postDelayed(expiry,64)
            return
        }
        clearWrites()
        confirmedEnd=if(ownsWord && next==cursor && candidatesStart==composingStart && candidatesEnd==next) next else -1
        if(hadIntermediate){
            if(confirmedEnd>=0){
                drainReleases()
                return
            }
            held.clear()
        }
        if(next != cursor) { decoder.clear(); corrections.clear(); review.clear(true) }
        if(ownsWord && (next!=cursor || candidatesStart!=composingStart || candidatesEnd!=next)) {
            DraftMetrics.active?.lostOwnership()
            finishWord()
            pending=null
            status()
        }
        cursor = next
        expectedPosition=if(next<0)newSelEnd else next
        pending?.let {
            if(next != it.at || (it.composition && (candidatesStart != composingStart || candidatesEnd != next)))
                invalidateRecovery()
        }
    }
    private fun queuePause(key:Char,tap:Tap?,risk:Double) {
        if(!ownsWord || bypass || !visible || !word.eligible || cursor<0) { review.clear();return }
        val expected=word.text
        val field=generation
        val start=composingStart
        val connection=currentInputConnection ?: return
        val source=decoder
        review.add(key,tap,risk,expected,decoder.contenders(),DraftMetrics.active) { fix ->
            if(field!=generation || source!==decoder || bypass || !visible || !isInputViewShown ||
                board?.touching!=false || !ownsWord || !Editing.owned(start,cursor,confirmedEnd,expected.length) ||
                composingStart!=start || word.text!=expected ||
                currentInputConnection!==connection || currentInputEditorInfo?.let(FieldPolicy::bypass)!=false)
                return@add false
            clearWrites()
            if(!connection.setComposingText(rendered(fix.text),1)) return@add false
            earlierEdit.clear()
            changes.record(expected,fix.text)
            word.replace(fix.text)
            cursor=start+fix.text.length
            confirmedEnd=-1
            decoder.clear(); corrections.clear()
            pending=Recovery(expected,cursor,true,true,fix.kinds)
            strip?.text="Undo"; strip?.isEnabled=true;updateRecoveryStyle()
            true
        }
    }
    private fun type(value:String,tap:Tap?){
        if(value=="shift" || value=="layout"){
            if(value=="shift")sentenceStart=false
            else if(sentenceStart && flag("autoCaps",true))board?.autoShift(true)
            return
        }
        if((value=="←" || value=="→") && !bypass){
            moveCursor(if(value=="←")-1 else 1,0,false)
            return
        }
        if(value=="Emoji"){
            tools?.show("Emoji")
            return
        }
        if(writes.uncertain && visible && !bypass){
            // Never put an editor command (especially Delete or Enter) in a delayed queue.
            if(held.size<4 && (tap!=null || value=="space")){
                held.addLast(value to tap)
                return
            }
            abandonUnconfirmed()
            drainReleases()
        }
        dispatchConfirmed(value,tap)
    }
    private fun dispatchConfirmed(value:String,tap:Tap?){
        val before=cursor
        dispatchKey(value,tap)
        DraftMetrics.active?.recovery(pending?.composition==true,ownsWord)
        if(strip?.isEnabled==true)updateRecoveryStyle()
        if(autoCase && !bypass && flag("autoCaps",true)){
            when(value){
                ".", "!", "?" -> sentenceStart=true
                "↵" -> {sentenceStart=true;board?.autoShift(true)}
                "space" -> if(sentenceStart)board?.autoShift(true)
                else -> sentenceStart=false
            }
        }
        if(ownsWord && cursor>before && confirmedEnd!=cursor)writes.sent(cursor)
        else if(!ownsWord || cursor<before)clearWrites()
    }
    private fun dispatchKey(value: String, tap: Tap?) {
        review.interrupt()
        val now=android.os.SystemClock.uptimeMillis()
        val shortcut=if(value=="space" && ownsWord && !bypass && visible && pending==null &&
            flag("periodShortcut") && Editing.owned(composingStart,cursor,confirmedEnd,word.text.length))
            Editing.period(word.text,now-lastSpace) else null
        lastSpace=if(value=="space")now else -1000L
        confirmedEnd=-1
        if(value=="⌫") review.clear(true)
        val ic = currentInputConnection ?: return
        if(value=="⌫" && pending?.composition==true && cursor==pending?.at &&
            !bypass && visible) {
            resolve(false)
            return
        }
        if(value=="⌫")changes.clear()
        if(tap==null || value.length!=1 || value.first() !in 'a'..'z')earlierEdit.clear()
        val earlier=pending?.takeIf { it.spelling && it.composition && it.at==cursor && ownsWord &&
            !bypass && visible && tap!=null && value.length==1 && value.first() in 'a'..'z' &&
            Editing.earlier(it.raw,word.text) }
        invalidateRecovery()
        if(shortcut!=null && ic.setComposingText(rendered(shortcut),1)){
            val original=word.text+" "
            word.replace(shortcut)
            cursor=composingStart+shortcut.length
            lastSpace=-1000L
            review.clear();decoder.clear();corrections.clear()
            pending=Recovery(original,cursor,true,true)
            strip?.text="Undo";strip?.isEnabled=true
            sentenceStart=true
            return
        }
        if(value=="⌫" && ownsWord && !bypass && visible && word.text.isNotEmpty() &&
            cursor==composingStart+word.text.length) {
            val shorter=word.text.dropLast(1)
            if(ic.setComposingText(rendered(shorter),1)) {
                corrections.erased()
                decoder.clear()
                cursor=composingStart+shorter.length
                if(shorter.isEmpty()) finishWord(true)
                else { word.replace(shorter) }
                return
            }
        }
        if(tap==null) corrections.clear()
        if(value=="←" || value=="→") {
            finishWord(true)
            sendDownUpKeyEvents(if(value=="←") KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
            cursor=-1
            return
        }
        val info=currentInputEditorInfo
        val newline=value=="↵" && ownsWord && !bypass && info!=null &&
            info.inputType and TYPE_TEXT_FLAG_MULTI_LINE!=0 &&
            (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION!=0 ||
                info.imeOptions and EditorInfo.IME_MASK_ACTION==EditorInfo.IME_ACTION_NONE) &&
            Composition.supported(word.text+"\n")
        val separator=if(newline)"\n" else when(value) { "space" -> " "; ".", "?", "!" -> value; else -> null }
        if(separator!=null && !bypass && cursor>=0) decoder.boundary()
        else if (tap == null || bypass || cursor < 0) decoder.clear()
        if (separator!=null && ownsWord) {
            val typed=word.text
            val replacement=decoder.onSpace(typed,OfflineWords.model,separator.single())
            if (replacement!=null && Composition.supported("$replacement$separator") && !bypass && cursor==composingStart+typed.length &&
                ic.setComposingText(rendered("$replacement$separator"),1)) {
                cursor=composingStart+replacement.length+1
                pending=Recovery("${decoder.liveUndo ?: typed}$separator",cursor,true,true)
                strip?.text="Undo"
                strip?.isEnabled=true
                if(typed!=replacement)DraftMetrics.active?.run { adjusted(true);revision(typed,replacement) }
                word.replace("$replacement$separator")
                queuePause(separator.single(),null,0.0)
                return
            }
        }
        val boundary=ownsWord && separator!=null && word.text.isNotEmpty() &&
            Composition.supported(word.text+separator)
        val capital=value.length==1 && value.first() in 'A'..'Z' && (!ownsWord || sentenceCase.atStart(word.text))
        val compose = !bypass && cursor>=0 && word.eligible &&
            (boundary || (tap!=null && value.length==1 && (value.first() in 'a'..'z' || capital))) && options().aim &&
            options().strength>0 && flag("words",true)
        if(!compose) finishWord(separator!=null || value=="↵" || value=="layout")
        when (if(newline && compose)"\n" else value) {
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
                val raw = separator ?: if(compose && capital) value.lowercase() else value
                if (!bypass && base !== ProfileStore.current) refresh()
                val risk = motion.risk(tap)
                val started=System.nanoTime()
                val result = if (tap==null || bypass || cursor<0) null
                             else decoder.decide(tap,risk ?: 0.0,
                                 if(compose) OfflineWords.model?.likelyDouble(word.text,tap.key) else null,
                                 if(compose) word.text else null,if(compose) OfflineWords.model else null)
                DraftMetrics.active?.run {
                    recordDecode(System.nanoTime()-started)
                    if(tap!=null && result!=null)observe(tap,result,decoder.alternative) else split()
                }
                val snapshot=base
                val canLearn=compose && tap!=null && result is Decision.Keep && decoder.revision==null &&
                    result.key==tap.key && !decoder.unfamiliar && (risk ?: 0.0)<.18 && flag("learn")
                if(!canLearn) corrections.clear()
                board?.ignored=result is Decision.Suppress
                if(compose) {
                    val prefix=word.text
                    if (!ownsWord) composingStart=cursor
                    sentenceCase.record(prefix,capital)
                    val change=decoder.revision
                    if(change!=null && ownsWord && prefix.endsWith(change.from)) {
                        val revised=prefix.dropLast(change.from.length)+change.to
                        if(ic.setComposingText(rendered(revised),1)) {
                            word.replace(revised)
                            cursor=composingStart+revised.length
                            val undo=decoder.liveUndo
                            if(undo!=null)earlierEdit.capture(undo,revised)
                            if(undo!=null)DraftMetrics.active?.run { adjusted(false);revision(prefix+raw,revised) }
                            pending=Recovery(undo ?: (prefix+raw),cursor,true,undo!=null)
                            strip?.text=if(undo!=null) "Undo" else "Adjusted taps · Undo"
                        } else {
                            finishWord()
                            decoder.clear()
                            if(ic.commitText(if(capital) value else raw,1)) cursor++
                        }
                    } else if (result is Decision.Suppress && ownsWord) {
                        pending=Recovery(prefix+raw,cursor,false)
                        strip?.text="Restore"
                    } else {
                        val letter=if(result is Decision.Replace) result.key else raw.first()
                        word.append(letter,tap?.at(1))
                        if(word.eligible && ic.setComposingText(rendered(word.text),1)) {
                            ownsWord=true
                            cursor++
                            if(canLearn && snapshot!=null ) {
                                corrections.literal(tap,snapshot.mode)?.let { signal ->
                                    ProfileStore.adapt(this,snapshot,signal,true) {}
                                }
                            }
                            if(result is Decision.Replace) {
                                pending=Recovery(prefix+raw,cursor,true)
                                strip?.text="Undo"
                            }
                        } else {
                            finishWord()
                            decoder.clear()
                            if(ic.commitText(if(capital) value else raw,1)) cursor++
                        }
                    }
                } else when(result) {
                    is Decision.Replace -> {
                        val proposed = if(raw.first().isUpperCase()) result.key.uppercase() else result.key.toString()
                        if(ic.setComposingText(proposed,1)) {
                            composingStart=cursor
                            cursor++
                            pending = Recovery(raw,cursor,true)
                            strip?.text = "Undo"
                        } else ic.commitText(raw,1)
                    }
                    Decision.Suppress -> {
                        pending = Recovery(raw,cursor,false)
                        strip?.text = "Restore"
                    }
                    else -> {
                        if(ic.commitText(raw,1) && cursor>=0) cursor += raw.length
                    }
                }
                if(earlier!=null && pending==null && compose && ownsWord && cursor==earlier.at+1 &&
                    word.text.endsWith(raw) && Composition.supported(earlier.raw+raw)){
                    pending=earlier.copy(raw=earlier.raw+raw,at=cursor)
                    strip?.text="Undo"
                }
                if(compose && ownsWord && tap!=null && !bypass){
                    val restore=earlierEdit.inverse(word.text)
                    if(pending==null && restore!=null && cursor==composingStart+word.text.length){
                        pending=Recovery(restore,cursor,true,true)
                        strip?.text="Undo"
                    }
                }
                if(compose) queuePause(raw.first(),tap,risk ?: 0.0)
                strip?.isEnabled = pending!=null
                if (pending == null && risk != null && risk >= .8) strip?.text = "Motion · literal"
            }
        }
    }
    private fun sendSticker(name:String){
        val ic=currentInputConnection ?: return
        val supported=currentInputEditorInfo?.contentMimeTypes?.any {
            android.content.ClipDescription.compareMimeTypes("image/gif",it)
        }==true
        if(!supported){
            Toast.makeText(this,"This field doesn’t accept GIFs",Toast.LENGTH_SHORT).show()
            return
        }
        finishWord()
        invalidateRecovery()
        decoder.clear()
        corrections.clear()
        cursor=-1
        val item=InputContentInfo(android.net.Uri.parse("content://$packageName.reactions/$name"),
            android.content.ClipDescription(name,arrayOf("image/gif")),null)
        if(!runCatching { ic.commitContent(item,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null) }.getOrDefault(false))
            Toast.makeText(this,"Couldn’t insert GIF",Toast.LENGTH_SHORT).show()
    }
    override fun onKeyDown(keyCode:Int,event:KeyEvent):Boolean {
        if(keyCode==KeyEvent.KEYCODE_BACK && tools?.open==true){
            tools?.close()
            return true
        }
        return super.onKeyDown(keyCode,event)
    }
    override fun onFinishInputView(finishingInput: Boolean) {
        clearSurface()
        generation++
        visible = false
        corrections.clear()
        motion.enable(false)
        finishWord()
        invalidateRecovery()
        decoder.clear()
        super.onFinishInputView(finishingInput)
    }
    override fun onWindowHidden() {
        clearSurface()
        visible = false
        corrections.clear()
        motion.enable(false)
        finishWord()
        invalidateRecovery()
        decoder.clear()
        super.onWindowHidden()
    }

    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        LocalRanker.trim()
    }
    override fun onDestroy() {
        clearWrites()
        clearSurface()
        review.clear()
        motion.enable(false)
        super.onDestroy()
    }

    override fun onFinishInput() {
        clearWrites()
        clearSurface()
        review.clear()
        generation++
        visible = false
        corrections.clear()
        motion.enable(false)
        word.reset(false)
        ownsWord=false
        pending=null
        decoder.clear()
        super.onFinishInput()
    }
}
