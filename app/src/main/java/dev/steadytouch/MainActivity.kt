package dev.steadytouch

import android.app.*
import android.os.*
import android.content.*
import android.graphics.*
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.view.inputmethod.*
import android.widget.*

class MainActivity : Activity() {
    private lateinit var body: LinearLayout
    private var atHome = true
    private var motion: MotionSession? = null
    private var replayMotion: LiveMotion? = null
    private val handler = Handler(Looper.getMainLooper())
    private val imm get() = getSystemService(InputMethodManager::class.java)
    private val enabled get() = imm.enabledInputMethodList.any { it.packageName == packageName }
    private val selected get() = Settings.Secure.getString(contentResolver,Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$packageName/")==true

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        OfflineWords.load(this)
        Shortcuts.load(this)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        home()
        ProfileStore.load(this) { if(atHome && !isDestroyed) home() }
    }
    override fun onResume() { super.onResume(); if(atHome) home() else replayMotion?.enable(flag("motion") && !flag("private")) }
    override fun onPause() { replayMotion?.enable(false); stopMotion(); super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
    @Deprecated("Back navigation")
    override fun onBackPressed() { if(atHome) finish() else home() }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && atHome && ::body.isInitialized && displayedSelection != selected) home()
    }
    private var displayedSelection = false

    private fun page(title: String, sub: String, main: Boolean = false): LinearLayout {
        replayMotion?.enable(false)
        replayMotion = null
        stats = null
        trial=null
        lab=null
        atHome = main
        stopMotion()
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken,0) }
        val root = stack()
        root.setOnApplyWindowInsetsListener { view, w ->
            @Suppress("DEPRECATION")
            view.setPadding(w.systemWindowInsetLeft,w.systemWindowInsetTop,w.systemWindowInsetRight,w.systemWindowInsetBottom)
            w
        }
        val scroll = ScrollView(this)
        body = stack().apply { pad(20,18) }
        scroll.addView(body)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
        val bar = stack(true)
        if(main) {
            val logo = ImageView(this).apply { setImageResource(R.drawable.mark); background = round(blue,10); clipToOutline=true }
            bar.addView(logo,LinearLayout.LayoutParams(dp(36),dp(36)))
            bar.put(label("  SteadyTouch",21,ink,true),weight=1f)
            bar.addView(label("●  Offline",14,teal,true))
        } else {
            bar.addView(action("‹  Home") { home() })
            bar.put(label("SteadyTouch",16,dim,true).apply { gravity=Gravity.END },weight=1f)
        }
        body.put(bar)
        body.put(label(title,30,ink,true),top=24)
        body.put(label(sub,16,dim),top=6)
        return root
    }
    private fun card(): LinearLayout = stack().apply {
        background=round(white,22); pad(16); body.put(this,top=16)
    }
    private var lab:EngineLab?=null
    private var trial:Trial?=null
    private var stats: PracticeStats? = null

    override fun dump(prefix: String, fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
        // Expose only aggregate counts for the active practice screen to an authorized ADB test.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0 && hasWindowFocus()) {
            stats?.let { writer.println(prefix + it.report()) }
            lab?.let { writer.println(prefix + it.report()) }
            trial?.let { writer.println(prefix + it.report()) }
        }
    }

    private fun home() {
        displayedSelection = selected
        val active=selected
        val p = ProfileStore.current
        val privateMode=flag("private")
        val title=when {
            privateMode -> "Private mode is on"
            active -> "Ready to type"
            else -> "Fewer extra taps"
        }
        val sub=when {
            privateMode -> "Your keys go through unchanged. You can turn help back on at any time."
            active -> "Open any message and type as usual. If a tap gets filtered by mistake, tap Restore."
            else -> "Try the keyboard here first. It catches quick repeats and helps with nearby letters."
        }
        page(title,sub,true)
        if(privateMode) body.put(action("Turn help back on",true) {
            prefs.edit().putBoolean("private",false).apply(); home()
        },top=14)
        val hero = card()
        hero.background=round("#1E3474",24)
        hero.put(label("TRY IT HERE",13,"#CBD7FF",true))
        hero.put(label("meet me",34,white,true),top=5)
        hero.put(label("Type this once normally, then try tapping the same letter several times quickly.",17,"#EAF0FF"),top=6)
        hero.put(action(if(privateMode) "Try help here only" else "Try the keyboard") { practice() },top=18)
        body.put(action("Test my typing",true) { trialScreen() },top=12)
        val demos=stack(true)
        demos.put(action("Touch replay") { replay() },56,1f)
        demos.put(action("Check a sentence") { sentence() },56,1.25f)
        body.put(demos,top=8)
        if(!active) {
            val setup=card()
            setup.put(label(if(enabled) "Choose your keyboard" else "Use it in other apps",20,ink,true))
            setup.put(label(if(enabled) "Select SteadyTouch in the list." else "Turn on SteadyTouch in Android settings, then come back here.",16,dim),top=6)
            setup.put(action(if(enabled) "Choose SteadyTouch" else "Enable SteadyTouch",true) {
                if(enabled) imm.showInputMethodPicker() else startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            },top=14)
        }
        val tune=card()
        tune.put(label(if(p==null) "Make it fit your hand" else "Personalized for you",20,ink,true))
        tune.put(label("Type four short words to fine-tune where you tap. You can skip this.",16,dim),top=6)
        tune.put(action(if(p==null) "Personalize typing" else "Practice again") { calibrate() },top=12)
        body.put(action("Settings & privacy") { settings() },top=14)
        if(applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            body.put(action("Engine Lab") { openLab() },top=8)
        }
    }

    private fun settings() {
        page("Settings & privacy","Your typing stays on this phone.")
        val main=card()
        fun choice(title:String,key:String,initial:Boolean) {
            main.put(Switch(this).apply {
                text=title; textSize=18f; setTextColor(Color.parseColor(ink))
                isChecked=flag(key,initial)
                setOnCheckedChangeListener { _,on -> prefs.edit().putBoolean(key,on).apply() }
            },60)
        }
        choice("Taller keys","large",false)
        choice("Vibrate on tap","haptic",true)
        choice("Private mode","private",false)
        main.put(label("Private mode turns off corrections, learning and motion sensing. Use it for codes and sensitive details.",15,dim),top=5)
        body.put(action("Switch keyboard") { imm.showInputMethodPicker() },top=16)
        body.put(action("Advanced options") { advanced() },top=10)
        body.put(action("My quick phrases") { shortcuts() },top=10)
    }

    private fun shortcuts() {
        page("My quick phrases","Save up to eight lowercase phrases. After four letters, tap a suggestion to finish typing. Avoid secrets.")
        val row=card()
        val field=EditText(this).apply {
            hint="on my way home"
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            isSaveEnabled=false
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        row.put(field,56)
        val add=action("Save phrase",true) {}
        add.isEnabled=false
        row.put(add,top=8)
        fun save(next:List<String>) {
            add.isEnabled=false
            Shortcuts.save(this,next) { ok ->
                if(row.isAttachedToWindow) {
                    if(ok) shortcuts() else { message("Could not save"); add.isEnabled=true }
                }
            }
        }
        add.setOnClickListener {
            val value=field.text.toString().trim().lowercase()
            if(value.length !in 6..38 || value.any { it !in 'a'..'z' && it!=' ' } || "  " in value)
                message("Use 6 to 38 letters and single spaces")
            else save((listOf(value)+Shortcuts.items).distinct().take(8))
        }
        Shortcuts.load(this) {
            if(row.isAttachedToWindow) {
                add.isEnabled=Shortcuts.items.size<8
                for(s in Shortcuts.items) body.put(action("Remove  ·  $s") { save(Shortcuts.items-s) },top=10)
            }
        }
    }

    private fun practice() {
        val privateMode=flag("private")
        val root=page("Try typing", if(privateMode) "Help is on here only. Other apps stay private. Try “meet me” or tap E quickly." else "Type at your own pace. Tap a suggestion to use it. Space checks spelling.")
        val summary=PracticeStats()
        if(!privateMode) stats=summary
        val profile=ProfileStore.current?.ready() ?: starter
        val decoder=IntentEngine(if(flag("learn")) profile else profile.copy(learning=Learning()),options())

        val pad=card()
        val raw=label("—",23,dim)
        val output=label("—",30,ink,true)
        pad.put(label("Your taps",15,dim,true))
        pad.put(raw,top=2)
        pad.put(label("With SteadyTouch",15,teal,true),top=14)
        pad.put(output,top=2)
        val before=StringBuilder()
        val after=StringBuilder()
        val note=label("Quick repeats will show up here.",16,teal,true).apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        body.put(note,top=12)
        val actions=stack(true)
        actions.pad(6,4)
        var undo: (() -> Unit)? = null
        var skipped=0
        val token=WordBuffer()
        val fix=action("Ready") { undo?.invoke() }
        var original:String?=null
        var phrase:String?=null
        val use=action("") {}
        actions.put(use,52,2.6f)
        fun display() {
            fun pair(text:StringBuilder)=text.toString().trimEnd().split(' ').takeLast(2).joinToString(" ")
            val shown=pair(after)
            phrase=if(original==null && flag("words",true) && options().aim && options().strength>0 &&
                shown.isNotEmpty() && !after.endsWith("  ")) {
                (Language.completion(shown,Shortcuts.items) ?: PhraseRescue.suggest(pair(before)).firstOrNull() ?: PhraseRescue.suggest(shown).firstOrNull())
                    ?.takeUnless { it==shown }
                    ?: if(!after.endsWith(" ")) {
                        val last=shown.substringAfterLast(' ')
                        OfflineWords.model?.suggestion(last)?.let { shown.dropLast(last.length)+it }
                    } else null
            } else null
            use.visibility=if(original!=null || phrase!=null) View.VISIBLE else View.GONE
            val label=if(phrase?.substringBeforeLast(' ',"")==shown.substringBeforeLast(' ',""))
                phrase?.substringAfterLast(' ') else phrase
            use.text=if(original!=null) "Undo" else "Use $label"
            fix.visibility=if(use.visibility==View.VISIBLE && undo==null) View.GONE else View.VISIBLE
            raw.text=before.takeLast(22).ifEmpty { "—" }
            output.text=after.takeLast(22).ifEmpty { "—" }
        }
        fun resetAction() {
            undo=null
            fix.text="Ready"
            fix.isEnabled=false
        }
        use.setOnClickListener {
            val old=original
            if(old==null) {
                val replacement=phrase ?: return@setOnClickListener
                val end=after.trimEnd().length
                val start=after.lastIndexOf(' ',after.lastIndexOf(' ',end-1)-1)+1
                original=after.toString()
                after.replace(start,end,replacement)
                note.text="Suggestion applied"
            } else {
                after.clear().append(old)
                original=null
                note.text="Kept your typing"
            }
            token.reset(after.endsWith(" "))
            decoder.clear(); summary.split(); resetAction(); display()
        }
        display()
        fun offer(text:String, replace:Boolean, value:Char) {
            fix.text=text; fix.isEnabled=true
            undo={
                if(replace && after.isNotEmpty()) after.deleteCharAt(after.lastIndex)
                after.append(value)
                token.reset(false)
                if(!replace) skipped--
                note.text="Updated your sample"
                decoder.clear(); summary.split(); resetAction(); display()
            }
        }
        resetAction()
        actions.put(fix,52,2f)
        actions.put(action("Clear") {
            original=null; before.clear(); after.clear(); skipped=0; token.reset(); decoder.clear(); summary.split()
            note.text="Try a new word"; resetAction(); display()
        },52,1f)
        root.put(actions)
        lateinit var board:Board
        board=Board(this) { key,tap ->
            original=null
            resetAction()
            if(tap==null) { if(key=="space") decoder.boundary() else decoder.clear(); summary.split() }
            when(key) {
                "⌫" -> {
                    token.reset(false)
                    if(before.isNotEmpty()) before.deleteCharAt(before.lastIndex)
                    if(after.isNotEmpty()) after.deleteCharAt(after.lastIndex)
                    note.text=""
                }
                "Switch" -> imm.showInputMethodPicker()
                "shift","layout","↵" -> token.reset(false)
                else -> {
                    val c=if(key=="space") ' ' else key.first()
                    fun matchCase(k:Char)=if(c.isUpperCase()) k.uppercaseChar() else k
                    before.append(c)
                    val typed=token.text
                    val corrected=if(c==' ' && flag("words",true) && options().aim && options().strength>0)
                        OfflineWords.model?.correction(typed) else null
                    val decision=if(tap==null) Decision.Keep(c) else decoder.decide(tap,replayMotion?.risk() ?: 0.0,
                        if(flag("words",true)) OfflineWords.model?.likelyDouble(typed,tap.key) else null,
                        if(c in 'a'..'z') typed else null,if(flag("words",true)) OfflineWords.model else null)
                    board.ignored=decision is Decision.Suppress
                    val alternative=decoder.alternative
                    if(tap!=null && !privateMode) summary.observe(tap,decision,alternative)
                    val change=decoder.revision
                    if(change!=null && after.endsWith(change.from)) {
                        val prior=after.toString()+c
                        after.replace(after.length-change.from.length,after.length,change.to)
                        token.reset()
                        after.toString().substringAfterLast(' ').forEach(token::append)
                        note.text="Grouped nearby taps"
                        fix.text="Undo grouping"; fix.isEnabled=true
                        undo={
                            after.clear().append(prior)
                            token.reset(false); decoder.clear(); summary.split()
                            note.text="Restored taps"; resetAction(); display()
                        }
                    } else when(decision) {
                        is Decision.Replace -> {
                            after.append(matchCase(decision.key))
                            note.text="Adjusted a nearby letter"
                            offer("Undo correction",true,c)
                        }
                        Decision.Suppress -> {
                            skipped++
                            note.text=if(skipped==1) "Skipped a quick repeat" else "Skipped $skipped quick repeats"
                            offer("Restore $c",false,c)
                        }
                        is Decision.Keep -> {
                            after.append(c)
                            note.text=when {
                                alternative!=null -> "Close to another key"
                                skipped>0 -> "Quick repeats skipped  ·  $skipped"
                                before.toString()==after.toString() -> "All taps kept"
                                else -> "Compare the two lines above"
                            }
                            if(alternative!=null) offer("Meant ${matchCase(alternative)}?",true,matchCase(alternative))
                        }
                    }
                    if(c==' ') {
                        if(corrected!=null && after.endsWith("$typed ")) {
                            after.replace(after.length-typed.length-1,after.length,"$corrected ")
                            note.text="Changed $typed to $corrected"
                            fix.text="Undo word"
                            fix.isEnabled=true
                            undo={
                                after.replace(after.length-corrected.length-1,after.length,"$typed ")
                                note.text="Kept your spelling"
                                resetAction(); display()
                            }
                        }
                        token.reset()
                    } else if(decision !is Decision.Suppress) token.append(after.last())
                    if(before.length>100) before.delete(0,50)
                    if(after.length>100) after.delete(0,50)
                }
            }
            display()
        }
        board.literal=privateMode
        if(!privateMode && flag("motion") && ProfileStore.current!=null) replayMotion=LiveMotion(this).also { it.enable(true) }
        board.posture={ replayMotion?.posture() ?: 0 }
        root.put(board)
    }

    private fun touchMap(p: Profile) {
        page("Your touch map","Each line shows the shift from a key’s center to your learned aim. These are learned averages, never a history of your typing.")
        val c = card()
        c.put(object: View(this) {
            private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas: Canvas) {
                val w=width/10f
                val h=height/3f
                for((key,point) in centers) {
                    val x=point.x.toFloat()*w
                    val y=point.y.toFloat()*h
                    val off=if(flag("learn")) p.offset(key) else p.offsets[key] ?: p.bias
                    val tx=x+off.x.toFloat()*w
                    val ty=y+off.y.toFloat()*h
                    paint.color=Color.parseColor("#EEF1FC")
                    canvas.drawRoundRect(x-w*.46f,y-h*.47f,x+w*.46f,y+h*.47f,10f,10f,paint)
                    paint.color=Color.parseColor(ink)
                    paint.textSize=w*.48f
                    paint.textAlign=Paint.Align.CENTER
                    canvas.drawText(key.uppercase(),x,y-h*.21f,paint)
                    paint.strokeWidth=dp(2).toFloat()
                    paint.color=Color.parseColor(dim)
                    canvas.drawCircle(x,y,w*.07f,paint)
                    paint.color=Color.parseColor(blue)
                    canvas.drawLine(x,y,tx,ty,paint)
                    canvas.drawCircle(tx,ty,w*.1f,paint)
                }
            }
        },190)
        val mode=listOf("First contact","Finger lift","Average position")[p.mode]
        c.put(label("Touch position   ·   $mode",17,ink,true),top=12)
        c.put(label("Shared offset  %+.0f%% across, %+.0f%% down".format(p.bias.x*100,p.bias.y*100),16,dim),top=10)
        c.put(label(if(p.window>0) "Repeat timing base   ·   ${p.window} ms" else "Using standard repeat protection.",16,dim),top=8)
        c.put(label("Feedback updates   ·   ${p.learning.updates}",16,dim),top=8)
        body.put(action("Compare typing errors",true) { replay() },top=16)
    }

    private fun advanced() {
        page("Advanced options","The keyboard works automatically. Only change these if you need to.")
        fun toggle(parent: LinearLayout, name: String, key: String, initial: Boolean) {
            parent.put(Switch(this).apply {
                text = name; textSize=16f; setTextColor(Color.parseColor(ink))
                isChecked=flag(key,initial)
                setOnCheckedChangeListener { _,value -> prefs.edit().putBoolean(key,value).apply() }
            },56)
        }
        val c=card()
        toggle(c,"Fix English words on Space","words",true)
        toggle(c,"Correct nearby letters","aim",true)
        toggle(c,"Filter quick repeats","repeat",true)
        val amount=label("Strength    ${options().strength}%",16,ink,true)
        c.put(amount,top=10)
        c.put(SeekBar(this).apply {
            max=100; progress=options().strength
            contentDescription="Assistance strength"
            setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar:SeekBar?,v:Int,user:Boolean) {
                    prefs.edit().putInt("strength",v).apply()
                    amount.text="Strength    $v%"
                }
                override fun onStartTrackingTouch(bar:SeekBar?) {}
                override fun onStopTrackingTouch(bar:SeekBar?) {}
            })
        },48)

        toggle(c,"Hold letters for 200 ms","dwell",false)

        val adaptive=card()
        adaptive.put(label("Personalization",20,ink,true))
        toggle(adaptive,"Learn from feedback","learn",false)
        adaptive.put(label("Confirm reinforces a correction. Undo and Restore protect letters you meant. Ignoring a suggestion teaches nothing. Turn off to use only calibration.",15,dim))
        val changes=ProfileStore.current?.learning?.updates ?: 0
        adaptive.put(label("Saved feedback   ·   $changes",16,blue,true),top=12)
        if(changes>0) adaptive.put(action("Forget feedback") {
            val p=ProfileStore.current ?: return@action
            ProfileStore.save(this,p.copy(learning=Learning())) { ok ->
                if(ok) advanced() else message("Could not clear feedback")
            }
        },top=10)
        toggle(adaptive,"Motion guard (beta)","motion",false)
        adaptive.put(label("Uses acceleration and rotation while typing in eligible fields. Movement reduces automatic corrections. Samples expire in under a second. Private mode stops the sensors.",15,dim))
        ProfileStore.current?.let { p -> body.put(action("Touch map") { touchMap(p) },top=12) }
        body.put(action("Compare typing errors") { replay() },top=10)
        body.put(action("Measure phone motion") { movement() },top=10)
        body.put(action("Typing check") { tryTyping() },top=10)
        body.put(action("Word list credits") {
            page("Word list credits","English frequency data adapted from wordfreq.")
            val credits=assets.open("english.txt").bufferedReader().useLines { lines ->
                lines.takeWhile { it.startsWith("#") }.joinToString("\n") { it.removePrefix("# ") }
            }
            body.put(label(credits,15,dim),top=16)
            body.put(label("Local ranking uses llama.cpp b5046 and optional Qwen2.5 0.5B Instruct (Apache 2.0).",16,ink,true),top=16)
            body.put(label(assets.open("llama-license.txt").bufferedReader().use { it.readText() },14,dim),top=10)
        },top=10)
        val privacy=card()

        privacy.put(label("Password and numeric fields use literal typing. Some verification fields look like ordinary text. Turn on Private before entering a code. Your calibration statistics are encrypted on this device.",15,dim))
        privacy.put(action("Delete touch profile") {
            AlertDialog.Builder(this).setTitle("Delete calibration?").setMessage("The keyboard will use its default settings for aim and repeats.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete") { _,_ ->
                    ProfileStore.save(this,null) { if(it) home() else message("Could not delete profile") }
                }.show()
        },top=16)
    }
    private fun message(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun tryTyping() {
        page("Typing check","Use fictional examples only. Tap a field to open your selected keyboard.")
        body.put(action("Choose keyboard") { imm.showInputMethodPicker() },top=16)
        fun field(h:String, type:Int) {
            val c=card()
            c.put(EditText(this).apply {
                hint=h; inputType=type; textSize=19f; isSaveEnabled=false
                importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            },60)
        }
        field("Try meet me at five",InputType.TYPE_CLASS_TEXT)
        field("Verification code",InputType.TYPE_CLASS_TEXT)
        field("Demo password",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        field("Numbers",InputType.TYPE_CLASS_NUMBER)
    }

    private fun openLab() {
        val root=page("Engine Lab","Copy each sample once. Only totals are shared with the debug monitor. Home clears this exercise.")
        val loading=label("Loading experimental models…",16,dim)
        body.put(loading,top=8)
        kotlin.concurrent.thread(isDaemon=true) {
            val models=V3Models.bundled
            handler.post {
                if(loading.isAttachedToWindow && !isDestroyed) {
                    loading.visibility=View.GONE
                    val profile=ProfileStore.current?.ready() ?: starter
                    val session=EngineLab(if(flag("learn")) profile else profile.copy(learning=Learning()),options(),
                        if(flag("words",true)) OfflineWords.model else null,models)
                    lab=session
                    labControls(root,session)
                }
            }
        }
    }

    private fun labControls(root:LinearLayout,session:EngineLab) {
        val pane=card()
        val heading=label("",16,blue,true)
        val prompt=label("",25,ink,true)
        val raw=label("",16,dim)
        val old=label("",17,ink)
        val updated=label("",19,teal,true).apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        pane.put(heading); pane.put(prompt,top=3); pane.put(raw,top=8); pane.put(old,top=4); pane.put(updated,top=4)
        if(!session.ready) {
            heading.text="Model unavailable"
            prompt.text="Your regular keyboard is unchanged."
            return
        }
        val detail=label("",14,dim)
        val slider=SeekBar(this).apply { contentDescription="Inspect contact" }
        body.put(detail,top=10); body.put(slider,42)
        fun inspect(index:Int) {
            val f=session.frames.getOrNull(index)
            val d=f?.adaptive
            raw.text="Raw     "+(f?.taps ?: "—")
            old.text="V2       "+(f?.baseline ?: "—")
            updated.text="V3.1   "+(d?.output ?: "—")
            detail.text=if(d==null) "Type naturally. Drag the slider to inspect earlier decisions." else buildString {
                append("Tap ${index+1} / ${session.frames.size}   ·   ${d.reason}   ·   ${f.elapsedUs} µs")
                if(d.tree!=null) {
                    append("\nGap ${d.gap?.toString() ?: "—"} ms   ·   Offset %.2f keys".format(d.offset))
                    append("\nExtra scores   Tree %.2f   GRU %.2f".format(d.tree,d.gru))
                    append("\nAlternative   ${d.runner ?: "—"}   ·   Margin %.2f".format(d.margin))
                }
            }
        }
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b:SeekBar?,i:Int,user:Boolean) { if(user) inspect(i) }
            override fun onStartTrackingTouch(b:SeekBar?) {}
            override fun onStopTrackingTouch(b:SeekBar?) {}
        })
        val actions=stack(true)
        val submit=action("Next",true) {}
        fun paint() {
            heading.text="Sample ${session.scores.size+1} of ${session.prompts.size}   ·   Experimental"
            prompt.text=session.prompts[session.scores.size]
            submit.text=if(session.scores.size==session.prompts.lastIndex) "Results" else "Next"
            submit.isEnabled=session.frames.isNotEmpty()
            slider.max=maxOf(0,session.frames.lastIndex); slider.progress=slider.max
            slider.isEnabled=session.frames.size>1
            inspect(session.frames.lastIndex)
        }
        var comparing=false
        val clear=action("Clear") { session.reset(); paint() }
        actions.put(clear,52,1f)
        actions.put(submit,52,1.5f)
        root.put(actions)
        fun showResults() {
            if(session.done) {
                page("Lab results","Edits needed to match each sample. Lower is better. No profile changes were made.")
                lab=session
                val c=card()
                val scores=session.scores
                c.put(label("Across ${scores.sumOf { it.characters }} characters",17,blue,true))
                val errors=scores.fold(LabErrors()) { total,s -> total+s.adaptive }
                c.put(label("V3.1     ${errors.total} edits",24,teal,true),top=10)
                c.put(label("Raw  ${scores.sumOf { it.raw }}     V2  ${scores.sumOf { it.v2 }}     V3  ${scores.sumOf { it.v3 }}",18,ink,true),top=8)
                c.put(label("V3.1 had ${errors.extra} extra, ${errors.missing} missing and ${errors.wrong} wrong characters.",16,dim),top=8)
                c.put(label("Backspaces in submitted samples   ${scores.sumOf { it.undoCount }}",15,dim),top=6)
                c.put(label("Raw  /  V2  /  V3  /  V3.1",16,ink,true),top=16)
                scores.forEachIndexed { i,s ->
                    c.put(label("${session.prompts[i]}     ·     ${s.raw}  /  ${s.v2}  /  ${s.v3}  /  ${s.adaptive.total}",16,dim),top=10)
                }
                val replay=card()
                replay.put(label("V3 with one change",18,ink,true))
                for((policy,name) in listOf(LabPolicy.BURST_ONLY to "Burst adaptation",
                    LabPolicy.AGREEMENT_ONLY to "Agreement on extra taps", LabPolicy.NO_DOUBLE to "No double protection",
                    LabPolicy.NO_CENTER to "No center protection", LabPolicy.NO_FALLBACK to "No uncertainty fallback")) {
                    replay.put(label("$name    ·    ${session.total(policy)} edits",15,dim),top=8)
                }
                body.put(action("New exercise",true) { openLab() },top=16)
            } else paint()
        }
        submit.setOnClickListener {
            val compare=session.comparison() ?: return@setOnClickListener
            comparing=true
            submit.isEnabled=false
            clear.isEnabled=false
            submit.text="Comparing…"
            kotlin.concurrent.thread(isDaemon=true) {
                val result=compare()
                handler.post {
                    if(lab===session && !isDestroyed && submit.isAttachedToWindow) {
                        session.accept(result)
                        comparing=false
                        clear.isEnabled=true
                        showResults()
                    }
                }
            }
        }
        val board=Board(this) { key,t ->
            if(comparing) return@Board
            when {
                key=="⌫" -> session.undo()
                session.frames.size>=64 -> message("Sample full. Tap Next or Clear.")
                t!=null || key=="space" -> session.add(Contact(t?.key ?: ' ',t))
            }
            paint()
        }
        root.put(board)
        paint()
    }

    private fun trialScreen() {
        val root=page("Test my typing","Copy each sample once. Extra taps are fine. Tap Next when you’re done.")
        val base=ProfileStore.current?.ready() ?: starter
        val session=Trial(if(flag("learn")) base else base.copy(learning=Learning()),options(),
            if(flag("words",true)) OfflineWords.model else null)
        trial=session
        var stream=session.stream()
        val input=mutableListOf<Contact>()
        val status=label("",15,blue,true)
        val prompt=label("",30,ink,true).apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=session.prompts.size }
        val raw=label("",17,dim)
        val output=label("",24,teal,true)
        val box=card()
        box.put(status)
        box.put(progress,10,top=6)
        box.put(prompt,top=6)
        box.put(label("Your taps",14,dim,true),top=10)
        box.put(raw)
        box.put(label("With SteadyTouch",14,teal,true),top=10)
        box.put(output)
        body.put(label("Only these samples are measured. Nothing is saved unless you choose to apply a better profile.",14,dim),top=10)
        val bar=stack(true)
        bar.pad(6,4)
        val next=action("Next",true) {}
        fun render():ResultLine {
            val n=session.index
            status.text=(if(n<session.trainCount) "Learning" else "Checking")+ "   ·   ${n+1} of ${session.prompts.size}"
            progress.progress=n+1
            prompt.text=session.prompts[n]
            val result=stream.result()
            raw.text=input.takeLast(22).joinToString("") { it.key.toString() }.ifEmpty { "—" }
            output.text=result.output.takeLast(22).ifEmpty { "—" }
            next.isEnabled=input.isNotEmpty()
            next.text=if(n==session.prompts.lastIndex) "See results" else "Next"
            return result
        }
        bar.put(action("Start over") { input.clear(); stream=session.stream(); render() },54,1f)
        bar.put(next,54,1.4f)
        next.setOnClickListener {
            if(input.isNotEmpty() && !session.done) {
                session.submit(input)
                input.clear()
                if(session.done) trialSummary(session) else { stream=session.stream(); render() }
            }
        }
        if(!flag("private") && flag("motion") && ProfileStore.current!=null)
            replayMotion=LiveMotion(this).also { it.enable(true) }
        lateinit var board:Board
        board=Board(this) { key,tap ->
            when {
                key=="⌫" -> { if(input.isNotEmpty()) { session.backspaces++; input.removeAt(input.lastIndex) }; stream=session.stream(); input.forEach(stream::push); render() }
                input.size>=96 -> message("Sample full. Tap Next or Start over.")
                key=="space" || key.length==1 -> {
                    val before=stream.result()
                    input+=Contact(if(key=="space") ' ' else key.first().lowercaseChar(),tap,replayMotion?.risk() ?: 0.0)
                    val start=System.nanoTime()
                    stream.push(input.last())
                    session.latency+=(System.nanoTime()-start)/1000
                    board.ignored=render().skipped>before.skipped
                }
            }
        }
        board.posture={ replayMotion?.posture() ?: 0 }
        root.put(bar); root.put(board); render()
    }

    private fun trialSummary(session:Trial) {
        page("Your results","We checked the last three samples separately. Fewer edits to match the prompt is better.")
        trial=session
        val check=session.validation
        val box=card()
        box.put(label("Across ${check.sumOf { it.length }} target characters",16,dim,true))
        box.put(label("Your taps     ${check.sumOf { it.raw }} edits",18,ink),top=12)
        box.put(label("Old filter     ${check.sumOf { it.prior }} edits",18,ink),top=8)
        box.put(label("Current profile     ${check.sumOf { it.current }} edits",18,ink),top=8)
        box.put(label("New profile     ${check.sumOf { it.candidate }} edits",20,teal,true),top=8)
        box.put(label("Grouped ${check.sumOf { it.filtered }} contacts. This counts decisions, not confirmed mistakes.",15,dim),top=12)
        val impact=card()
        val delta=check.sumOf { it.raw-it.candidate }
        impact.put(label(when {
            delta>0 -> "$delta fewer edits than raw typing"
            delta<0 -> "${-delta} more edits than raw typing"
            else -> "Same edit count as raw typing"
        },19,ink,true))
        impact.put(label("Double letters present   ${session.keptDoubles} / ${session.doubles}",16,teal,true),top=8)
        val timing=session.latency.sorted()
        if(timing.isNotEmpty()) impact.put(label("Entire exercise   ·   ${session.backspaces} backspaces\nFilter median ${timing[timing.size/2]} µs   ·   p95 ${timing[(timing.lastIndex*.95).toInt()]} µs",15,dim),top=8)
        body.put(label(when {
            session.candidate==null -> "Too few clear matches to fit a new profile. Your settings are unchanged."
            session.canSave -> "The new profile helped on these samples. Applying it replaces your old calibration and feedback."
            else -> "No clear improvement across all three checks. Your settings are unchanged."
        },17,ink,true),top=16)
        if(session.canSave) {
            val save=action("Apply new profile",true) {}
            save.setOnClickListener {
                save.isEnabled=false
                ProfileStore.save(this,session.candidate!!) { ok ->
                    if(save.isAttachedToWindow) {
                        if(ok) practice() else { save.isEnabled=true; message("Could not save profile") }
                    }
                }
            }
            body.put(save,top=14)
        }
        body.put(action("Try again") { trialScreen() },top=12)
        body.put(action("Try the keyboard") { practice() },top=8)
    }

    private fun calibrate() {
        val root=page("Follow the blue key","Tap at your own pace. Extra taps are fine.")
        val lesson=WordPractice()
        val c=card()
        val step=label("",16,blue,true)
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=lesson.total }
        val letters=stack(true).apply { gravity=Gravity.CENTER }
        val cue=label("",21,ink,true).apply {
            gravity=Gravity.CENTER
            accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
            pad(8,14)
        }
        c.put(step); c.put(progress,14,top=10); c.put(letters,76,top=14)
        val tip=label("",17,dim).apply { gravity=Gravity.CENTER }
        c.put(tip,top=12)
        lateinit var board:Board
        fun paint() {
            step.text="Word ${lesson.step+1} of ${lesson.words.size}"
            progress.progress=lesson.completed
            letters.removeAllViews()
            letters.contentDescription=lesson.word
            for ((i,char) in lesson.word.withIndex()) {
                val active=i==lesson.index
                val completed=i<lesson.index
                val box=label(char.toString(),32,when {
                    active -> white
                    completed -> teal
                    else -> dim
                },true).apply {
                    gravity=Gravity.CENTER
                    background=round(when {
                        active -> blue
                        completed -> "#D6F5E7"
                        else -> "#EEF1F6"
                    },12)
                    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                letters.addView(box,LinearLayout.LayoutParams(0,dp(64),1f).apply { setMargins(dp(2),0,dp(2),0) })
            }
            board.target=lesson.target
            val letter=lesson.target?.uppercase()
            cue.text=when {
                lesson.done -> "All four words complete"
                letter==null -> "✓  ${lesson.word}"
                lesson.double -> "Tap $letter again"
                else -> "Tap $letter"
            }
            tip.text=when {
                lesson.target==null -> "Word complete"
                lesson.double -> "This word has two ${letter}s together."
                else -> "Green letters are done."
            }
        }
        board=Board(this,true) { _,tap ->
            if(tap!=null && lesson.target!=null) {
                val result=lesson.hit(tap)
                board.ignored=result==WordPractice.Result.EXTRA || result==WordPractice.Result.OTHER
                when(result) {
                    WordPractice.Result.EXTRA -> tip.text="Extra tap ignored. Keep going."
                    WordPractice.Result.OTHER -> tip.text="Take your time. Look for the blue key."
                    WordPractice.Result.ACCEPTED -> paint()
                    WordPractice.Result.COMPLETE -> {
                        paint()
                        handler.postDelayed({
                            if(board.isAttachedToWindow && !isDestroyed) {
                                if(lesson.done) finishPractice(lesson)
                                else { lesson.advance(); paint() }
                            }
                        },620)
                    }
                }
            }
        }
        root.put(cue)
        root.put(board)
        paint()
    }

    private fun finishPractice(lesson:WordPractice) {
        val p=lesson.profile()
        page("All done","You typed all four words. Extra taps didn’t change your progress.")
        val c=card()
        c.put(label("✓   19 letters completed",20,teal,true))
        c.put(label(if(p==null) "Your taps varied a lot, so we'll keep your current settings. Quick repeat protection is still available." else
            "Save your new settings to adjust how the keyboard reads your taps. This replaces your previous practice results.",17,dim),top=12)
        if(p!=null) {
            val save=action("Save & try it",true) {}
            save.setOnClickListener {
                save.isEnabled=false
                ProfileStore.save(this,p) { ok ->
                    if(save.isAttachedToWindow && !isDestroyed) {
                        if(ok) practice() else { save.isEnabled=true; message("Could not save. Please try again.") }
                    }
                }
            }
            c.put(save,top=20)
        } else c.put(action("Try the keyboard",true) { practice() },top=18)
        body.put(action("Keep current settings") { home() },top=14)
    }

    private fun sentence() {
        val root=page("Check a sentence","Use a sample or type your own. Suggestions stay on this phone.")
        val text=StringBuilder()
        val evidence=mutableListOf<Point?>()
        val box=card()
        val input=label("",22,ink,true)
        val status=label("",15,dim)
        val use=action("",true) {}
        val check=action("Check wording",true) {}
        val sample=action("Example") {}
        var version=0
        var original:String?=null
        var suggestion:String?=null
        fun update() {
            version++
            input.text=text.toString().ifEmpty { "Type here" }
            check.isEnabled=text.isNotEmpty()
            use.visibility=if(original==null && suggestion==null) View.GONE else View.VISIBLE
            use.text=if(original!=null) "Undo" else "Use “$suggestion”"
            status.text=if(LocalRanker.installed(this)) "Qwen 0.5B available offline" else "Offline dictionary"
        }
        fun replace(value:String,points:List<Point?> = List(value.length) { null }) {
            evidence.clear(); evidence.addAll(points)
            original=null; suggestion=null; text.clear().append(value); update()
        }
        box.put(input)
        box.put(status,top=10)
        box.put(use,top=10)
        val actions=stack(true)
        actions.put(sample,56,1f)
        actions.put(action("Clear") { replace("") },56,1f)
        actions.put(check,56,1.8f)
        root.put(actions)
        sample.setOnClickListener { replace("helllo wprld") }
        use.setOnClickListener {
            val prior=original
            if(prior!=null) replace(prior)
            else {
                original=text.toString()
                text.clear().append(suggestion)
                evidence.clear(); repeat(text.length) { evidence+=null }
                update()
                status.text="Applied on this screen"
            }
        }
        check.setOnClickListener {
            val ticket=++version
            val raw=text.toString().trim()
            status.text="Checking on device…"
            check.isEnabled=false
            LocalRanker.check(this,raw,evidence.drop(text.indexOfFirst { it!=' ' }.coerceAtLeast(0)).take(raw.length)) { result ->
                if(version==ticket && check.isAttachedToWindow) {
                    suggestion=result.proposed
                    original=null
                    update()
                    status.text=result.method+"  ·  "+result.elapsed+" ms"+if(suggestion==null) "  ·  Kept your text" else ""
                }
            }
        }
        root.put(Board(this) { key,tap ->
            val prior=text.toString()
            if(key=="⌫") replace(prior.dropLast(1),evidence.dropLast(1))
            else if(text.length<72 && (key.length==1 || key=="space")) {
                replace(prior+(if(key=="space") " " else key),evidence+tap?.at(1))
            }
        })
        update()
        sample.performClick()
    }

    private fun replay() {
        val root=page("Touch replay","Try “meet me” or any sample. Watch which taps become letters.")
        val base=ProfileStore.current?.ready() ?: starter
        val p=if(flag("learn")) base else base.copy(learning=Learning())
        val opts=options()
        val words=if(flag("words",true)) OfflineWords.model else null
        val contacts=mutableListOf<Contact>()
        val plot=TouchPlot(this,p)
        val box=card()
        val raw=label("Your taps     —",17,dim)
        val result=label("Result     —",21,teal,true)
        val info=label("Dots show your learned key centers.",14,dim)
        box.put(raw); box.put(result,top=4); box.put(plot,122,top=8); box.put(info,top=6)
        val frames=mutableListOf<Triple<String,String,String>>()
        val compare=label("",15,dim)
        body.put(compare,top=10)
        var stream=ContactStream(p,opts,words)
        var ticket=0
        fun display(n:Int) {
            plot.shown=n
            val f=frames.getOrNull(n-1)
            raw.text="Your taps     "+(f?.first?.takeLast(22) ?: "—")
            result.text="Result     "+(f?.second?.takeLast(22) ?: "—")
            info.text=f?.third ?: "Dots show your learned key centers."
            plot.contentDescription=info.text
        }
        if(flag("motion") && !flag("private") && ProfileStore.current!=null)
            replayMotion=LiveMotion(this).also { it.enable(true) }
        lateinit var board:Board
        fun add(c:Contact,path:List<Point>) {
            if(contacts.size>=64) return
            ticket++
            val before=stream.result()
            contacts+=c; stream.push(c)
            val after=stream.result()
            val grouped=after.skipped>before.skipped
            val changed=!grouped && after.output.lastOrNull()!=c.key
            val label=when {
                after.revisions>before.revisions -> "Grouped a return movement"
                grouped -> "Grouped a repeat"
                changed -> "Adjusted aim"
                else -> "Kept tap"
            }
            val color=if(grouped) "#BF5505" else if(changed) blue else teal
            plot.add(path,color)
            board.ignored=grouped
            frames+=Triple(contacts.joinToString("") { it.key.toString() },after.output,
                "$label   ·   ${contacts.size} taps   ·   ${after.skipped} grouped")
            display(contacts.size)
            compare.text=""
        }
        fun reset() {
            ticket++; stream=ContactStream(p,opts,words)
            frames.clear(); contacts.clear(); plot.reset(); display(0); compare.text=""
        }
        board=Board(this) { key,t ->
            if(key=="⌫") {
                if(contacts.isNotEmpty()) {
                    ticket++; contacts.removeAt(contacts.lastIndex); frames.removeAt(frames.lastIndex)
                    plot.pop(); stream=ContactStream(p,opts,words); contacts.forEach(stream::push)
                    display(contacts.size); compare.text=""
                }
            } else if(t!=null || key=="space") {
                add(Contact(t?.key ?: ' ',t,replayMotion?.risk() ?: 0.0),if(t!=null) board.practicePath() else emptyList())
            }
        }
        board.capturePath=true
        val bar=stack(true)
        bar.put(action("Clear") { reset() },54,1f)
        bar.put(action("Compare") {
            if(contacts.isNotEmpty()) {
                ticket++; display(contacts.size)
                val temp=contacts.toList()
                fun line(o:Options,old:Boolean=false)=replayContacts(temp,p,o,words,old).output
                val timer=StringBuilder()
                var last:Tap?=null
                for(c in temp) {
                    val t=c.tap
                    if(t!=null && last?.key==t.key && t.down-last.up in 0..99) continue
                    timer.append(c.key); last=t
                }
                val first="100 ms timer    $timer\nAim only    ${line(opts.copy(repeats=false))}\nRhythm only    ${line(opts.copy(aim=false))}"
                val prior="\nOld filter    ${line(opts,true)}\nFull filter    ${line(opts)}"
                val noMotion=if(replayMotion!=null) "\nWithout motion    "+
                    replayContacts(temp.map { it.copy(motion=0.0,tap=it.tap?.copy(posture=0)) },p,opts,words).output else ""
                compare.text=first+prior+noMotion
                compare.post { compare.requestRectangleOnScreen(Rect(0,0,compare.width,compare.height)) }
            }
        },54,1.3f)
        bar.put(action("Slow replay",true) {
            val id=++ticket
            fun play(n:Int) {
                if(id!=ticket || !plot.isAttachedToWindow) return
                display(n)
                if(n<frames.size) plot.postDelayed({ play(n+1) },465)
            }
            play(0)
        },54,1.55f)
        board.posture={ replayMotion?.posture() ?: 0 }
        root.put(bar); root.put(board)
    }
    private fun stopMotion() { motion?.stop(); motion=null }
    private fun movement() {
        page("Phone motion","Experimental • Hold the phone as you would when typing. The sensors measure phone movement. They cannot independently measure finger motion or diagnose tremor.")
        val c=card()
        val result=label("No samples saved",18,ink,true)
        c.put(result)
        c.put(action("Sample for 8 seconds",true) {
            stopMotion()
            motion=MotionSession(this) { result.text=it }
            motion?.start()
        },top=16)
        c.put(action("Stop") { stopMotion(); result.text="Stopped" },top=8)
        body.put(label("This sample stays separate from typing. The optional Motion guard uses a short live window when enabled under Assistance & privacy.",16,dim),top=14)
    }
}
