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
    private var stats: PracticeStats? = null

    override fun dump(prefix: String, fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
        // Expose only aggregate counts for the active practice screen to an authorized ADB test.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0 && hasWindowFocus())
            stats?.let { writer.println(prefix + it.report()) }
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
    }

    private fun practice() {
        val privateMode=flag("private")
        val root=page("Try typing", if(privateMode) "Help is on here only. Other apps stay private. Try “meet me” or tap E quickly." else "Type at your own pace. Tap a suggestion to use it. Space checks spelling.")
        val summary=PracticeStats()
        if(!privateMode) stats=summary
        val profile=ProfileStore.current?.ready() ?: starter
        val decoder=Decoder(if(flag("learn")) profile else profile.copy(learning=Learning()),options())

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
                (PhraseRescue.suggest(pair(before)).firstOrNull() ?: PhraseRescue.suggest(shown).firstOrNull())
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
            if(tap==null) { decoder.clear(); summary.split() }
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
                        if(flag("words",true)) OfflineWords.model?.likelyDouble(typed,tap.key) else null)
                    board.ignored=decision is Decision.Suppress
                    val alternative=decoder.alternative
                    if(tap!=null && !privateMode) summary.observe(tap,decision,alternative)
                    when(decision) {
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

    private fun replay() {
        val root=page("Compare errors","Type the prompt once without backspacing. All models see the same practice taps.")
        val prompt="meet apple coffee"
        val taps=mutableListOf<Tap>()
        val risks=mutableListOf<Double?>()
        if(flag("motion") && !flag("private") && ProfileStore.current != null) {
            replayMotion = LiveMotion(this).also { it.enable(true) }
            body.put(label("Motion guard on • Scores stay in this practice session.",14,teal),top=8)
        }
        val out=card()
        out.put(label(prompt,23,blue,true))
        val typed=label("Start typing…",19)
        out.put(typed,top=8)
        val report=label("",16,dim)
        body.put(report,top=12)
        fun run() {
            val profile=ProfileStore.current?.ready() ?: starter
            val text=StringBuilder()
            fun evaluate(name:String, opts:Options, timer:Boolean=false, learned:Boolean=flag("learn"), withMotion:Boolean=false) {
                val decoder=Decoder(if(learned) profile else profile.copy(learning=Learning()),opts)
                val result=StringBuilder()
                val started=System.nanoTime()
                var last:Tap?=null
                for((index,t) in taps.withIndex()) {
                    val prev=last
                    if(timer && prev!=null && prev.key==t.key && t.down-prev.up in 0..99) continue
                    last=t
                    when(val d=decoder.decide(t, if(withMotion) risks[index] ?: 0.0 else 0.0)) {
                        is Decision.Keep -> result.append(d.key)
                        is Decision.Replace -> result.append(d.key)
                        Decision.Suppress -> Unit
                    }
                }
                val us=(System.nanoTime()-started)/1000/maxOf(1,taps.size)
                text.append("$name    ${editDistance(prompt,result.toString())} edits  ·  ${us}µs/tap\n$result\n")
            }
            evaluate("Literal",Options(false,false))
            evaluate("100 ms timer",Options(false,false),true)
            run {
                evaluate("Aim",options().copy(aim=true,repeats=false))
                evaluate("Rhythm",options().copy(aim=false,repeats=true))
                if(flag("learn") && profile.learning.updates>0)
                    evaluate("Before feedback",options().copy(aim=true,repeats=true), learned=false)
                evaluate("Combined",options().copy(aim=true,repeats=true))
                if(replayMotion!=null) {
                    evaluate("With motion",options().copy(aim=true,repeats=true),withMotion=true)
                    val eligible=taps.count { it.key in centers }
                    text.append("Fresh motion scores on ${risks.count { it != null }} of $eligible letters.")
                }
            }
            report.text=text.toString()
        }
        val board=Board(this,true) { _,t ->
            if(t!=null && taps.size<64) {
                risks.add(replayMotion?.risk())
                taps.add(t)
                typed.text=taps.map { it.key }.joinToString("")
                report.text=""
            }
        }
        val actions=stack(true)
        actions.put(action("Start over") { taps.clear(); risks.clear(); report.text=""; typed.text="Start typing…" },weight=1f)
        actions.put(action("Compare",true) { run() },weight=1f)
        root.put(actions)
        root.put(action("Space") { if(taps.size<64) { taps.add(Tap(' ',0,0,emptyList())); risks.add(null) }; typed.text=taps.map { it.key }.joinToString(""); report.text="" })
        root.put(board)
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
