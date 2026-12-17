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
    private var tick: Runnable? = null
    private val handler = Handler(Looper.getMainLooper())
    private val imm get() = getSystemService(InputMethodManager::class.java)
    private val enabled get() = imm.enabledInputMethodList.any { it.packageName == packageName }
    private val selected get() = Settings.Secure.getString(contentResolver,Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$packageName/")==true

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        home()
        ProfileStore.load(this) { if(atHome && !isDestroyed) home() }
    }
    override fun onResume() { super.onResume(); if(atHome) home() }
    override fun onPause() { stopMotion(); super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
    @Deprecated("Back navigation")
    override fun onBackPressed() { if(atHome) finish() else home() }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && atHome && ::body.isInitialized && displayedSelection != selected) home()
    }
    private var displayedSelection = false

    private fun page(title: String, sub: String, main: Boolean = false): LinearLayout {
        atHome = main
        stopMotion()
        tick?.let { handler.removeCallbacks(it) }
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
    private fun home() {
        displayedSelection = selected
        val p = ProfileStore.current
        page(if(selected) "Keyboard active" else "Your keyboard",
            "Personalize how the keys respond to your touch. Practice before you enable it.",true)
        val hero = card()
        hero.background=round("#223477",22)
        hero.put(label(if(p==null) "GUIDED SETUP   /   ABOUT 2 MIN" else "YOUR TOUCH PROFILE",13,"#CBD4FF",true))
        hero.put(label(if(p==null) "Find your natural aim" else "${p.count} taps calibrated",23,white,true),top=9)
        hero.put(label(if(p==null) "Tap highlighted letters, then try a few doubles. Take as long as you need." else
            "Aim offset  %+.0f%% horizontally, %+.0f%% vertically. ".format(p.bias.x*100,p.bias.y*100) +
            if(p.window>0) "Repeat guard ready." else "Repeat guard needs more practice.",16,"#E4E9FF"),top=7)
        hero.put(action(if(p==null)"Start calibration" else "Recalibrate") { calibrate() },top=18)
        if(p!=null) hero.put(action("View touch map") { touchMap(p) },top=8)
        val setup=card()
        setup.put(label("Use in other apps",20,ink,true))
        setup.put(label("Android will ask you to allow this keyboard. SteadyTouch keeps your typing off the network.",15,dim),top=6)
        setup.put(action(if(enabled)"1   Enabled   ·   Manage" else "1   Enable keyboard",!enabled) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        },top=14)
        setup.put(action(if(selected)"2   Selected   ·   Switch" else "2   Choose SteadyTouch",enabled && !selected) {
            imm.showInputMethodPicker()
        },top=9)
        body.put(action("Try the keyboard",true) { tryTyping() },top=16)
        body.put(action("Assistance & privacy") { settings() },top=10)
        body.put(action("Compare typing errors") { replay() },top=10)
        body.put(action("Measure phone motion") { movement() },top=10)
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
                    val off=p.offsets[key] ?: p.bias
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
        c.put(label(if(p.window>0) "Repeat timing base   ·   ${p.window} ms" else "Repeat protection needs three deliberate pairs.",16,dim),top=8)
        body.put(action("Compare typing errors",true) { replay() },top=16)
    }

    private fun settings() {
        page("Assistance & privacy","Adjust each feature separately. Aim and repeat filtering use your calibration.")
        fun toggle(parent: LinearLayout, name: String, key: String, initial: Boolean) {
            parent.put(Switch(this).apply {
                text = name; textSize=16f; setTextColor(Color.parseColor(ink))
                isChecked=flag(key,initial)
                setOnCheckedChangeListener { _,value -> prefs.edit().putBoolean(key,value).apply() }
            },56)
        }
        val c=card()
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
        toggle(c,"Taller keys","large",false)
        toggle(c,"Hold letters for 200 ms","dwell",false)
        toggle(c,"Touch vibration","haptic",true)
        val privacy=card()
        toggle(privacy,"Always type literally","private",false)
        privacy.put(label("Password and numeric fields use literal typing. Some verification fields look like ordinary text. Turn on Private before entering a code. Your calibration statistics are encrypted on this device.",15,dim))
        privacy.put(action("Delete touch profile") {
            AlertDialog.Builder(this).setTitle("Delete calibration?").setMessage("Assistance will stop until you calibrate again.")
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
        val root=page("Find your aim","Tap each highlighted letter naturally. Misses near the target help us learn.")
        val prompts = centers.keys.shuffled()+centers.keys.shuffled()+"nmertoyu".toList()
        val labels = mutableListOf<Label>()
        val gaps = mutableListOf<Long>()
        val pairs = "eopfl"
        var rhythm = false
        var first: Tap? = null
        val start=SystemClock.elapsedRealtime()
        val count=label("",15,blue,true)
        val target=label("",44,ink,true).apply { gravity=Gravity.CENTER; accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val progress = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=65 }
        body.put(count,top=20); body.put(progress,12,top=8); body.put(target)
        val save=action("Finish early",true) {}
        val nextStep=action("Practice doubles now") {
            if(labels.size>=12) {
                rhythm=true
                first=null
                (body.getChildAt(1) as TextView).text="Find your rhythm"
                (body.getChildAt(2) as TextView).text="Tap each letter twice at your usual speed. Save at any time."
            }
        }
        body.put(nextStep,top=10)
        lateinit var board: Board
        var saving=false
        fun update() {
            val i=labels.size
            val seconds=(SystemClock.elapsedRealtime()-start)/1000
            count.text=if (rhythm) "Double letters   ${gaps.size} / 5   ·   ${seconds}s" else "Aim   $i / 60   ·   ${seconds}s"
            progress.progress=if(rhythm) 60+gaps.size else i
            val next=if(rhythm) pairs.getOrNull(gaps.size) else prompts.getOrNull(i)
            nextStep.visibility=if(!rhythm && labels.size>=12) View.VISIBLE else View.GONE
            board.target=next
            target.text=when {
                next==null -> "Done"
                rhythm -> if(first==null) "$next$next" else "$next ✓"
                else -> "$next"
            }
            save.isEnabled = labels.size>=12 && !saving
            save.text=if(rhythm) "Save calibration" else "Finish early"
        }
        fun finishPractice() {
            val p=Trainer.fit(labels,gaps)
            if(p==null) { message("Not enough consistent taps. Try again at your own pace."); return }
            saving=true; update()
            ProfileStore.save(this,p) { ok ->
                saving=false
                if(ok) { message("Calibration saved on this phone"); home() }
                else { message("Could not save calibration"); update() }
            }
        }
        board = Board(this,true) { key,tap ->
            if (!saving && tap!=null && !tap.overlap) {
                if(!rhythm) {
                    labels.add(Label(prompts[labels.size],tap))
                    if(labels.size==60) {
                        rhythm=true
                        (body.getChildAt(1) as TextView).text="Find your rhythm"
                        (body.getChildAt(2) as TextView).text="Tap each letter twice at your usual speed. You can skip this step by saving."
                    }
                } else if (key==pairs.getOrNull(gaps.size)?.toString()) {
                    val previous=first
                    if(previous==null || tap.down-previous.up>2000) first=tap
                    else {
                        gaps.add(tap.down-previous.up); first=null
                        if(gaps.size==5) finishPractice()
                    }
                } else first=null
                update()
            }
        }
        root.put(board)
        save.setOnClickListener { finishPractice() }
        root.put(save,54)
        tick = object: Runnable {
            override fun run() { update(); handler.postDelayed(this,1000) }
        }.also { it.run() }
    }

    private fun replay() {
        val root=page("Compare errors","Type the prompt once without backspacing. All models see the same practice taps.")
        val prompt="meet apple coffee"
        val taps=mutableListOf<Tap>()
        val out=card()
        out.put(label(prompt,23,blue,true))
        val typed=label("Start typing…",19)
        out.put(typed,top=8)
        val report=label("",16,dim)
        body.put(report,top=12)
        fun run() {
            val profile=ProfileStore.current
            val text=StringBuilder()
            fun evaluate(name:String, opts:Options, timer:Boolean=false) {
                val decoder=Decoder(profile,opts)
                val result=StringBuilder()
                val started=System.nanoTime()
                var last:Tap?=null
                for(t in taps) {
                    val prev=last
                    if(timer && prev!=null && prev.key==t.key && t.down-prev.up in 0..99) continue
                    last=t
                    when(val d=decoder.decide(t)) {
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
            if(profile!=null) {
                evaluate("Aim",options().copy(aim=true,repeats=false))
                evaluate("Rhythm",options().copy(aim=false,repeats=true))
                evaluate("Combined",options().copy(aim=true,repeats=true))
            } else text.append("Calibrate to compare personalized models.")
            report.text=text.toString()
        }
        val board=Board(this,true) { _,t ->
            if(t!=null && taps.size<64) {
                taps.add(t)
                typed.text=taps.map { it.key }.joinToString("")
                report.text=""
            }
        }
        val actions=stack(true)
        actions.put(action("Start over") { taps.clear(); report.text=""; typed.text="Start typing…" },weight=1f)
        actions.put(action("Compare",true) { run() },weight=1f)
        root.put(actions)
        root.put(action("Space") { if(taps.size<64) taps.add(Tap(' ',0,0,emptyList())); typed.text=taps.map { it.key }.joinToString(""); report.text="" })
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
        body.put(label("This experiment stays separate from typing. The keyboard never samples motion in other apps.",16,dim),top=14)
    }
}
