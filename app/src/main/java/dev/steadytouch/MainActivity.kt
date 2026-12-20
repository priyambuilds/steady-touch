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

class MainActivity : KeypopActivity() {
    private var motion: MotionSession? = null
    private var replayMotion: LiveMotion? = null
    private val review by lazy { PauseReview(this) }
    private val handler = Handler(Looper.getMainLooper())
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        kotlin.concurrent.thread(isDaemon=true) { V3Models.bundled }
        LocalRanker.prepare(this)
        OfflineWords.load(this)
        Shortcuts.load(this)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        startFlow()
        ProfileStore.load(this) { if(atHome && !isDestroyed) home() }
    }
    override fun onResume() {
        super.onResume()
        refreshFlow()
        replayMotion?.enable((flag("motion") || body.tag=="sensorCheck") && !flag("private"))
    }
    override fun onPause() { review.clear(true); replayMotion?.enable(false); stopMotion(); super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
    @Deprecated("Back navigation")
    override fun onBackPressed() { goBack() }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(!hasFocus) review.clear(true)
        if(hasFocus)refreshFlow()
    }

    override fun page(title:String,sub:String,main:Boolean):LinearLayout {
        enterPage()
        review.clear()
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
            val bottom=w.systemWindowInsetBottom
            val dock=dockedKeyboard
            @Suppress("DEPRECATION")
            view.setPadding(w.systemWindowInsetLeft,w.systemWindowInsetTop,w.systemWindowInsetRight,if(dock!=null)0 else bottom)
            dock?.setPadding(0,0,0,maxOf(dp(12),bottom))
            w
        }
        val scroll = ScrollView(this)
        body = stack().apply { pad(20,12) }
        scroll.addView(body)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
        root.setBackgroundColor(Color.WHITE)
        if(android.os.Build.VERSION.SDK_INT>=30){
            val lightBars=android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(lightBars,lightBars)
        }
        if(title.isNotEmpty()){
            header(title)
            if(sub.isNotEmpty())body.put(label(sub,16,dim),top=16)
        }
        body.arrive(14,0,1f,320)
        return root
    }
    private fun card(): LinearLayout = stack().apply {
        background=round("#F4F5F8",22); pad(16); body.put(this,top=16)
    }
    private var lab:EngineLab?=null
    private var trial:Trial?=null
    private var stats: PracticeStats? = null

    override fun dump(prefix: String, fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
        // Expose only aggregate counts for the active practice screen to an authorized ADB test.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0 && hasWindowFocus()) {
            (stats ?: DraftMetrics.active.takeIf{body.tag=="draft"})?.let {
                writer.println(prefix + it.report())
                writer.println(prefix + it.spellingReport())
                writer.println(prefix + it.decoderReport())
                writer.println(prefix + it.contextReport())
                writer.println(prefix + it.pauseReport())
                replayMotion?.let { m -> writer.println(prefix+"motion fused=${m.fused} missing=${m.missing}") }
            }
            lab?.let { writer.println(prefix + it.report()) }
            trial?.let { writer.println(prefix + it.report()) }
        }
    }

    private val samples=listOf(
        "world" to "owrld",
        "can you please help me with the next meeting" to "cazn yoiou plese hvhelp mmmme wawith ths net meetttting",
        "the world is here. open the atlas" to "the wworrll is here. open the atlas",
        "coffee book meeting tomorrow" to "coffee book meeting tomorrow"
    )

    private fun compare(index:Int=0) {
        val dictionary=OfflineWords.model
        if(dictionary==null) { message("Preparing offline words. Please try again shortly."); return }
        val root=page("Compare typing","Copy the line or play a fictional example. No profile changes.")
        val target=samples[index].first
        val stored=ProfileStore.current
        val profile=stored?.ready() ?: starter
        val opts=options()
        val test=Comparison(if(flag("learn")) profile else profile.copy(learning=Learning()),
            opts,if(flag("words",true)) dictionary else null,Shortcuts.items)
        val timing=mutableListOf<Long>()
        val box=card()
        box.put(label("COPY   ·   ${index+1} / ${samples.size}",13,blue,true))
        box.put(label(target,22,ink,true),top=4)
        val raw=label("—",17,dim)
        val out=label("—",22,teal,true)
        out.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        box.put(label("Your taps",14,dim,true),top=12)
        box.put(raw)
        box.put(label("With SteadyTouch",14,teal,true),top=8)
        box.put(out)
        val info=label("",14,dim)
        body.put(info,top=8)
        if(!flag("private") && flag("motion") && stored!=null)
            replayMotion=LiveMotion(this).also { it.enable(true) }
        var example=false
        val bar=stack(true).apply { pad(6,4) }
        val play=action("Play example") {}
        val finish=action("Compare",true) {}
        val reset=action("Reset") { compare(index) }
        fun render() {
            raw.text=test.raw.takeLast(65).ifEmpty { "—" }
            out.text=test.output.takeLast(65).ifEmpty { "—" }
            play.isEnabled=test.size==0
            finish.isEnabled=test.size>0
            info.text=when {
                example -> "Synthetic taps · motion off"
                replayMotion==null -> "Motion off · ${test.size} contacts"
                else -> "Motion matched on ${replayMotion?.fused} taps · ${test.size} contacts"
            }
        }
        fun push(contact:Contact) {
            val start=System.nanoTime()
            test.push(contact)
            timing+=(System.nanoTime()-start)/1000
        }
        val board=Board(this) { key,tap ->
            if(!example) {
                val c=if(key=="space") ' ' else key.singleOrNull()?.lowercaseChar()
                when {
                    key=="⌫" -> { test.undo(); if(timing.isNotEmpty()) timing.removeAt(timing.lastIndex) }
                    c==null || c !in "abcdefghijklmnopqrstuvwxyz .?!" -> message("Use letters and spaces for this check")
                    test.size>=128 -> message("Tap Compare to finish")
                    else -> push(Contact(c,tap,replayMotion?.risk(tap) ?: .0))
                }
                render()
            }
        }
        board.posture={ replayMotion?.posture() ?: 0 }
        play.setOnClickListener {
            example=true
            replayMotion?.enable(false)
            replayMotion=null
            val sample=samples[index].second
            var i=0
            fun step() {
                if(!out.isAttachedToWindow || isFinishing || isDestroyed || body.tag!="compare") return
                val c=sample[i]
                val time=170L*i
                push(Contact(c,centers[c]?.let { p -> Tap(c,time,time+70,List(3){p}) }))
                i++
                render()
                finish.isEnabled=i==sample.length
                if(!finish.isEnabled) handler.postDelayed({ step() },85)
            }
            step()
        }
        body.tag="compare"
        finish.setOnClickListener {
            finish.isEnabled=false
            play.isEnabled=false
            val fused=if(example) 0 else replayMotion?.fused ?: 0
            val times=timing.sorted()
            val rawText=test.raw
            val isExample=example
            example=true
            kotlin.concurrent.thread(isDaemon=true) {
                val result=test.score(target)
                handler.post {
                    if(!out.isAttachedToWindow || isDestroyed) return@post
                    val change=result.rawEdits-result.finalEdits
                    val title=when {
                        change>0 -> "$change fewer edits"
                        change<0 -> "${-change} extra edits"
                        else -> "Same edit count"
                    }
                    page(title,if(isExample) "Fictional example · same simulated taps for each pass." else
                        "Your exercise · the target was used only for scoring.")
                    val c=card()
                    c.put(label(target,19,ink,true))
                    fun row(name:String,value:String) {
                        c.put(label("$name   ·   ${editDistance(target,value)} edits",14,dim,true),top=14)
                        c.put(label(value.ifEmpty { "—" },18,ink))
                    }
                    row("Original taps",rawText)
                    row("Touch filter only",result.physical)
                    row("Standard profile + spelling",result.standard)
                    if(fused>0) row("Without motion",result.noMotion)
                    row(if(stored!=null) "Personalized" else "Full correction",result.assisted)
                    if(stored!=null){
                        val advantage=editDistance(target,result.standard)-result.finalEdits
                        c.put(label(when {
                            advantage>0 -> "Personal fit saved $advantage edits on this line."
                            advantage<0 -> "Standard fit needed ${-advantage} fewer edits on this line."
                            else -> "Both fits needed the same number of edits."
                        },16,ink,true),top=12)
                    }
                    body.put(action("Next example",true) { compare((index+1)%samples.size) },top=12)
                    body.put(action("Repeat this check") { compare(index) },top=8)
                    val detail=card()
                    detail.put(label("On this phone",18,ink,true))
                    detail.put(label("${times.size} contacts · $fused matched with motion",15,dim),top=8)
                    if(times.isNotEmpty()) detail.put(label("Decoder median ${times[times.size/2]} µs · p95 ${times[(times.size*95-1)/100]} µs",15,dim),top=8)
                    detail.put(label("Local spelling and neural repair only. Qwen is excluded so both passes use identical settings. Results describe this sample.",15,dim),top=8)
                }
            }
        }
        bar.put(reset,54,1f)
        bar.put(play,54,1.5f)
        bar.put(finish,54,1.3f)
        root.put(bar)
        root.put(keyboardSurface(board))
        render()
    }

    private fun sensorCheck() {
        if(flag("private")) return
        val root=page("Sensor check","For this screen only. Type the line below to compare motion on and off. Nothing is saved.")
        body.tag="sensorCheck"
        val sensor=LiveMotion(this)
        replayMotion=sensor
        sensor.enable(true)
        val target="coffee book meeting"
        val view=card()
        view.put(label(target,22,ink,true))
        val status=label("Waiting for samples…",16,dim)
        view.put(status,top=8)
        val out=label("—",20,teal,true)
        view.put(out,top=8)
        val profile=ProfileStore.current?.ready() ?: starter
        val test=Comparison(if(flag("learn")) profile else profile.copy(learning=Learning()),options(),
            if(flag("words",true)) OfflineWords.model else null)
        fun refresh() {
            if(body.tag!="sensorCheck" || isDestroyed) return
            status.text="Matched taps  ${sensor.fused}   ·   Unmatched  ${sensor.missing}\n"+
                when(sensor.posture()) { 1 -> "Flat"; 2,3 -> "Tilted"; 4 -> "Upright"; else -> "Waiting for orientation" }
            handler.postDelayed({ if(status.isAttachedToWindow) refresh() },400)
        }
        refresh()
        val end=action("Compare motion",true) {}
        end.isEnabled=false
        val board=Board(this) { key,tap ->
            if(key=="⌫") test.undo() else if(key=="space" || tap!=null)
                test.push(Contact(tap?.key ?: ' ',tap,sensor.risk(tap) ?: .0))
            out.text=test.output.takeLast(50)
            end.isEnabled=test.size>0
        }
        board.posture={sensor.posture()}
        end.setOnClickListener {
            end.isEnabled=false
            board.visibility=View.GONE
            sensor.enable(false)
            body.tag="report"
            val fused=sensor.fused
            status.text="Scoring the same touches…"
            kotlin.concurrent.thread(isDaemon=true) {
                val result=test.score(target)
                handler.post {
                    if(status.isAttachedToWindow) {
                        status.text="Matched taps  $fused\nMotion off  ${editDistance(target,result.noMotion)} edits\nMotion on  ${result.finalEdits} edits"
                        if(fused==0) status.append("\nNo matched readings. Try again.")
                        end.text="Repeat sensor check"
                        end.isEnabled=true
                        end.setOnClickListener { sensorCheck() }
                    }
                }
            }
        }
        root.put(end,52)
        root.put(keyboardSurface(board))
    }

    private fun performance() {
        page("Device check","Checks on this phone use only fixed fictional text. All results stay on this screen.")
        val quick=stack(true)
        quick.put(action("Test sensors") { sensorCheck() }.apply { isEnabled=!flag("private") },weight=1f)
        val chip=action("Test chips") {}
        quick.put(chip,weight=1f)
        body.put(quick,top=10)
        val chips=label("",16,teal,true)
        body.put(chips,top=4)
        chip.setOnClickListener {
            chip.isEnabled=false
            chips.text="Checking available processors…"
            kotlin.concurrent.thread(isDaemon=true) {
                val report=Acceleration.benchmark()
                handler.post {
                    if(chip.isAttachedToWindow) {
                        chips.text=report+"\nMean per ranking · fixed input · NNAPI where available"
                        chip.isEnabled=true
                    }
                }
            }
        }
        val top=card()
        top.put(label(Build.MANUFACTURER+" "+Build.MODEL,20,ink,true))
        val sensors=getSystemService(android.hardware.SensorManager::class.java)
        val sensorNames=listOf(android.hardware.Sensor.TYPE_ACCELEROMETER to "Acceleration",
            android.hardware.Sensor.TYPE_GYROSCOPE to "Rotation").map { (kind,name) ->
                "$name · "+if(sensors.getDefaultSensor(kind)!=null) "available" else "unavailable"
            }
        top.put(label(sensorNames.joinToString("\n"),16,dim),top=8)
        val info=label("",16,dim)
        top.put(info,top=8)
        val models=card()
        models.put(label("Offline intelligence",18,ink,true))
        models.put(label("Neural word ranking · "+if(NeuralRepair.available) "ready" else "unavailable"))
        models.put(label("Sequence repair · "+if(SequenceRepair.load()) "ready" else "unavailable"))
        val q=label(LocalRanker.status())
        models.put(q)
        val result=label("Measure the optional model with a fixed pair of sentences.",16,dim)
        val button=action("Time local ranking",true) {}
        models.put(button,top=12)
        models.put(result,top=10)
        var running=false
        val battery=getSystemService(BatteryManager::class.java)
        val power=getSystemService(PowerManager::class.java)
        var wall=SystemClock.elapsedRealtime()
        var cpu=android.os.Process.getElapsedCpuTime()
        fun refreshMetrics() {
            if(body.tag!="metrics" || isDestroyed) return
            val now=SystemClock.elapsedRealtime()
            val used=android.os.Process.getElapsedCpuTime()
            val percent=(used-cpu)*100/maxOf(1,now-wall)
            val thermal=if(Build.VERSION.SDK_INT>=29) " · heat level ${power.currentThermalStatus}/6" else ""
            info.text="Battery ${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%$thermal\n"+
                "App memory ${Debug.getPss()/1024} MB · CPU $percent% of one core"
            wall=now; cpu=used
            q.text=LocalRanker.status()
            button.isEnabled=!running && !flag("private") && LocalRanker.readyToUse()
            handler.postDelayed({ if(info.isAttachedToWindow) refreshMetrics() },1500)
        }
        body.tag="metrics"
        button.setOnClickListener {
            running=true
            button.isEnabled=false
            result.text="Ranking two alternatives…"
            val start=SystemClock.elapsedRealtime()
            val accepted=LocalRanker.measure(this) { ok ->
                running=false
                if(result.isAttachedToWindow) result.text=if(ok)
                    "Completed in ${SystemClock.elapsedRealtime()-start} ms. Repeat for a warm run."
                else "Skipped or unavailable. Check memory and power settings."
            }
            if(!accepted) { running=false; result.text="Busy or in power saving mode. Try again later." }
        }
        refreshMetrics()
    }

    private fun diagnostics() {
        page("Developer tools","Compare historical engines and inspect fictional samples here.")
        body.put(action("Compare typing") { compare() },top=12)
        body.put(action("Device check") { performance() },top=10)
        body.put(action("Touch replay") { replay() },top=16)
        body.put(action("Engine Lab") { openLab() },top=8)
        body.put(action("Test my typing") { trialScreen() },top=8)
        body.put(action("Legacy calibration") { calibrate() },top=8)
    }

    override fun settings() {
        page("Privacy & help")
        body.put(title("You’re in control."),top=22)
        body.put(label("Typing stays on this phone. Use Private for codes and sensitive details.",17,dim),top=10)
        val main=card()
        fun choice(title:String,key:String,initial:Boolean) {
            main.put(Switch(this).apply {
                text=title; textSize=18f; setTextColor(Color.parseColor(ink))
                isChecked=flag(key,initial)
                setOnCheckedChangeListener { _,on -> prefs.edit().putBoolean(key,on).apply() }
            },60)
        }
        choice("Number and phone keypads","smartPads",true)
        choice("High contrast keyboard","contrast",false)
        choice("Reduce motion","reduce",false)
        choice("Learn from edits","learn",false)
        choice("Vibrate on tap","haptic",true)
        choice("Private mode","private",false)
        main.put(label("Private mode turns off corrections, learning and motion sensing. Use it for codes and sensitive details.",15,dim),top=5)
        body.put(link("Choose keyboard tools"){
            AlertDialog.Builder(this).setTitle("Show in More tools")
                .setMultiChoiceItems(optionalTools.toTypedArray(),BooleanArray(optionalTools.size){toolEnabled(optionalTools[it])}){_,i,on->
                    prefs.edit().putBoolean("show${optionalTools[i]}",on).apply()
                }.setPositiveButton("Done",null).show()
        })
        body.menuItem(R.drawable.silk_arrow_uup_left_regular,pink,"Undo & restore"){help()}
        body.menuItem(R.drawable.silk_keyboard_regular,sky,"Switch keyboard"){imm.showInputMethodPicker()}
        body.menuItem(R.drawable.silk_chat_circle_dots_regular,yellow,"My quick phrases"){shortcuts()}
        body.menuItem(R.drawable.silk_sliders_horizontal_regular,coral,"Advanced options"){advanced()}
        body.menuItem(R.drawable.silk_waveform_bold,sky,"Offline voice typing"){
            if(android.os.Build.VERSION.SDK_INT<31 || !android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
                message("No on-device speech recognizer available")
            }else if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED){
                message("Open Voice in keyboard tools and tap Start to dictate.")
            }else AlertDialog.Builder(this).setTitle("Allow offline dictation?")
                .setMessage("Only Voice → Start listens. Android’s on-device recognizer processes the audio. No audio is stored by SteadyTouch.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->
                    requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO),82)
                }.show()
        }
        body.put(link("Try different keypads"){tryTyping()})
        if(!flag("private"))body.put(link("Compare my touch profile"){compare()})
        body.put(link("Timed typing check"){
            page("Timed typing check")
            backAction={settings()}
            body.study{settings()}
        })
        body.put(link("About & licences"){about()})
        body.put(link("Replay introduction"){welcome()})
        if(debugBuild)body.put(link("Developer tools"){diagnostics()},top=10)
        body.tag="settings"
    }
    private fun about(){
        page("About SteadyTouch")
        backAction={settings()}
        body.put(wordmark(),top=24)
        @Suppress("DEPRECATION")
        val version=packageManager.getPackageInfo(packageName,0).versionName
        body.put(label("Version $version · Android prototype",16,dim),top=8)
        body.put(label("Typing runs on this phone. No account or internet permission is needed. The app you type into still receives the text you enter.",17,ink),top=20)
        body.put(label("Review important messages before sending. Tap Undo for a correction or Restore for a filtered tap. Use the shield for private typing.",17,ink),top=16)
        body.put(label("Personalization saves encrypted fit statistics. You can delete the profile in Advanced options and remove saved phrases under My quick phrases.",16,dim),top=16)
        body.put(title("Credits",25),top=24)
        body.put(label("The dictionary uses wordfreq 3.1.1 by Robyn Speer, adapted for English typing under CC BY-SA 4.0. Models trained with public CC0 sentences from Tatoeba. Optional Qwen weights are separate.",16,dim),top=10)
        for((name,file) in listOf("Dictionary attribution" to "english.txt","Phosphor icons" to "phosphor-license.txt","llama.cpp" to "llama-license.txt")){
            body.put(link(name){
                val notice=assets.open(file).bufferedReader().useLines{ lines ->
                    lines.takeWhile{file!="english.txt" || it.startsWith("#") || it.isBlank()}
                        .joinToString("\n"){it.removePrefix("# ")}
                }
                AlertDialog.Builder(this).setTitle(name).setMessage(notice).setPositiveButton("Close",null).show()
            })
        }
    }
    private fun modelOptions(){
        val model=card()
        model.put(label(LocalRanker.status(),17,ink,true))
        model.put(label("Optional offline sentence ranking. Select the Qwen2.5 Instruct Q4_K_M GGUF file (0.5B, 491 MB or 1.5B, 1.12 GB). Basic corrections work without it.",15,dim),top=6)
        model.put(action("Import verified model") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),90)
        },top=10)
    }

    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        LocalRanker.trim()
    }

    @Deprecated("System document picker")
    override fun onActivityResult(request:Int,result:Int,data:Intent?) {
        super.onActivityResult(request,result,data)
        if(request!=90 || result!=RESULT_OK) return
        val uri=data?.data ?: return
        message("Checking the model on this device…")
        LocalRanker.install(this,uri) { ok ->
            if(!isDestroyed) {
                message(if(ok) "Model ready" else "Import failed. Select the original Qwen Q4_K_M file.")
                if(body.tag=="advanced") advanced()
            }
        }
    }

    private fun shortcuts() {
        page("My quick phrases","Save up to 24 words or phrases. With learning on, an extra repeated letter in a saved spelling can be fixed automatically. Avoid secrets.")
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
            if(value.length !in 2..38 || value.any { it !in 'a'..'z' && it!=' ' } || "  " in value)
                message("Use 2 to 38 letters and single spaces")
            else save((listOf(value)+Shortcuts.items).distinct().take(24))
        }
        Shortcuts.load(this) {
            if(row.isAttachedToWindow) {
                add.isEnabled=Shortcuts.items.size<24
                for(s in Shortcuts.items) body.put(action("Remove  ·  $s") { save(Shortcuts.items-s) },top=10)
            }
        }
    }

    override fun practice() {
        val privateMode=flag("private")
        val root=page()
        header("Try typing",if(introducing)link("Skip"){setup()} else null)
        if(introducing){body.put(progressPills(2),top=13);backAction={trust()}}
        body.put(label("When can we meet?",19).apply{background=round("#D9EFFF",21);pad(16)},top=18)
        val summary=PracticeStats()
        if(!privateMode) stats=summary
        val profile=ProfileStore.current?.ready() ?: starter
        val effective=if(flag("learn")) profile else profile.copy(learning=Learning())
        review.configure(if(privateMode)null else effective)
        val decoder=TypingEngine(effective,options(),verifier=if(privateMode) null else LocalRanker.verifier(this,summary::verified,summary),phrases={ Shortcuts.items })

        val pad=stack().apply{
            background=round(white,20).apply{setStroke(dp(2),0xffd6dae2.toInt())}
            pad(15,12)
        }
        body.put(pad,top=12)
        val replay=PracticeReplay()
        val raw=label("—",20,dim)
        val output=label("—",28,ink,true).apply {
            accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
            setTextIsSelectable(false)
        }
        val changes=stack().apply{visibility=View.GONE}
        changes.put(label("Your taps",14,dim,true))
        changes.put(raw,top=2)
        changes.put(label("With SteadyTouch",14,dim,true),top=8)
        pad.put(changes)
        output.textSize=22f
        output.hint="Type your reply"
        output.setHintTextColor(Color.parseColor(dim))
        pad.put(output,top=2)
        body.put(label(if(privateMode)"Help is on here only. Other apps stay private." else "Private practice · Nothing is sent",14,dim),top=10)
        val show=link("Show changes"){}
        body.put(show)
        val before=StringBuilder()
        val after=StringBuilder()
        val note=label("Type at your own pace.",15,teal,true)
        val details=stack()
        details.put(note)
        if(!privateMode)details.put(link("Replay my practice"){
            val frames=replay.snapshot()
            if(frames.isEmpty()){message("Type a few letters first");return@link}
            val panel=stack().apply{pad(20)}
            val progress=label("",15,dim)
            val taps=label("",19,ink)
            val result=label("",22,ink,true)
            panel.put(progress)
            panel.put(label("Your taps",15,dim),top=12)
            panel.put(taps)
            panel.put(label("With SteadyTouch",15,dim),top=12)
            panel.put(result)
            var i=0
            val controls=stack(true)
            val previous=action("Previous"){}
            val next=action("Next"){}
            controls.put(previous,52,1f);controls.put(next,52,1f)
            panel.put(controls,top=14)
            fun draw(){
                progress.text="Step ${i+1} of ${frames.size}"
                taps.text=frames[i].taps
                result.text=frames[i].result
                previous.isEnabled=i>0
                next.isEnabled=i<frames.lastIndex
                if(result.motionAllowed)result.arrive(5,0,1f,160)
            }
            previous.setOnClickListener{i--;draw()}
            next.setOnClickListener{i++;draw()}
            draw()
            AlertDialog.Builder(this).setTitle("Recent practice").setView(panel)
                .setPositiveButton("Done",null).show()
        })
        body.put(details)
        details.visibility=View.GONE
        show.setOnClickListener{
            val visible=changes.visibility==View.VISIBLE
            changes.visibility=if(visible)View.GONE else View.VISIBLE
            details.visibility=changes.visibility
            if(output.text.isEmpty() || output.text=="—")output.text=if(visible)"" else "—"
            show.text=if(visible)"Show changes" else "Hide changes"
        }
        val actions=stack(true)
        actions.pad(6,4)
        var undo: (() -> Unit)? = null
        var spellingUndo=false
        var skipped=0
        val token=WordBuffer(sentence=true)
        val fix=action("Undo") { review.clear(true); undo?.invoke() }
        fix.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        fun display() {
            fix.alpha=if(fix.isEnabled)1f else .5f
            if(!privateMode)replay.add(before.toString(),after.toString())
            raw.text=before.takeLast(22).ifEmpty { "—" }
            val shown=after.takeLast(Composition.LIMIT).ifEmpty { if(changes.visibility==View.VISIBLE)"—" else "" }.toString()
            output.showPracticeText(shown,fix.isEnabled)
            output.post {
                if(output.isAttachedToWindow && output.lineCount>2) {
                    output.requestRectangleOnScreen(android.graphics.Rect(0,maxOf(0,output.height-80),output.width,output.height),true)
                }
            }
        }
        fun resetAction() {
            undo=null
            spellingUndo=false
            fix.text="Undo"
            fix.isEnabled=false
            fix.alpha=.5f
        }
        display()
        fun offer(text:String, replace:Boolean, value:Char) {
            fix.text=text; fix.isEnabled=true
            undo={
                if(replace && after.isNotEmpty()) after.deleteCharAt(after.lastIndex)
                after.append(value)
                if(token.eligible) token.replace((if(replace) token.text.dropLast(1) else token.text)+value)
                if(!replace) skipped--
                note.text="Updated your sample"
                decoder.clear(); summary.split(); resetAction(); display()
            }
        }
        resetAction()
        actions.put(fix,52,1.5f)
        actions.put(action("Clear") {
            review.clear()
            replay.clear();before.clear(); after.clear(); skipped=0; token.reset(); decoder.clear(); summary.split()
            note.text="Try a new word"; resetAction(); display()
        },52,1f)
        actions.put(action(if(introducing)"Continue" else "Done",true){if(introducing)personalize() else home()},52,1.25f)
        root.put(actions)
        lateinit var board:Board
        board=Board(this) { key,tap ->
            if(key=="shift" || key=="layout")return@Board
            review.interrupt()
            if(key!="space" && key!="↵" && (key.length!=1 || key[0] !in "abcdefghijklmnopqrstuvwxyz .?!")) review.clear(true)
            if(key=="⌫" && (spellingUndo || fix.text=="Undo correction" || fix.text=="Undo grouping") && undo!=null) {
                undo?.invoke()
                return@Board
            }
            resetAction()
            if(tap==null) { if(key in listOf("space",".","?","!","↵")) decoder.boundary() else decoder.clear(); summary.split() }
            when(key) {
                "⌫" -> {
                    if(token.text.isNotEmpty()) token.replace(token.text.dropLast(1)) else token.reset(false)
                    if(before.isNotEmpty()) before.deleteCharAt(before.lastIndex)
                    if(after.isNotEmpty()) after.deleteCharAt(after.lastIndex)
                    note.text=""
                }
                "Switch" -> imm.showInputMethodPicker()
                else -> {
                    val c=if(key=="space") ' ' else if(key=="↵") '\n' else key.first()
                    fun matchCase(k:Char)=if(c.isUpperCase()) k.uppercaseChar() else k
                    before.append(c)
                    val typed=token.text
                    val started=System.nanoTime()
                    val corrected=if(c in " .?!\n" && flag("words",true) && options().aim && options().strength>0)
                        decoder.onSpace(typed,OfflineWords.model,c) else null
                    val risk=replayMotion?.risk(tap) ?: 0.0
                    val decision=if(tap==null) Decision.Keep(c) else decoder.decide(tap,risk,
                        if(flag("words",true)) OfflineWords.model?.likelyDouble(typed,tap.key) else null,
                        if(c in 'a'..'z') typed else null,if(flag("words",true)) OfflineWords.model else null)
                    if(!privateMode) summary.recordDecode(System.nanoTime()-started)
                    board.ignored=decision is Decision.Suppress
                    val alternative=decoder.alternative
                    if(tap!=null && !privateMode) summary.observe(tap,decision,alternative)
                    val change=decoder.revision
                    if(change!=null && after.endsWith(change.from)) {
                        val spelling=decoder.liveUndo
                        spellingUndo=spelling!=null
                        if(spellingUndo) { summary.adjusted(false); summary.revision(typed,change.to) }
                        val prior=if(spelling!=null) after.dropLast(typed.length).toString()+spelling else after.toString()+c
                        after.replace(after.length-change.from.length,after.length,change.to)
                        token.replace(typed.dropLast(change.from.length)+change.to)
                        note.text=if(spelling!=null) "Spelling adjusted" else "Adjusted recent taps"
                        fix.text=if(spelling!=null) "Undo word" else "Undo grouping"
                        fix.isEnabled=true
                        undo={
                            after.clear().append(prior)
                            token.replace(spelling ?: (typed+c))
                            if(spelling!=null) { decoder.reject(spelling); summary.reverted() } else decoder.clear()
                            summary.split()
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
                                skipped>0 -> "Quick repeats skipped  ·  $skipped"
                                before.toString()==after.toString() -> "All taps kept"
                                else -> "Compare the two lines above"
                            }
                        }
                    }
                    if(c in " .?!\n") {
                        if(corrected!=null && after.endsWith("$typed$c")) {
                            after.replace(after.length-typed.length-1,after.length,"$corrected$c")
                            val prior=decoder.liveUndo ?: typed
                            spellingUndo=true
                            if(corrected!=typed) { summary.adjusted(true); summary.revision(typed,corrected) }
                            note.text="Spelling adjusted"
                            fix.text="Undo word"
                            fix.isEnabled=true
                            undo={
                                after.replace(after.length-corrected.length-1,after.length,"$prior$c")
                                token.replace("$prior$c")
                                decoder.reject(prior)
                                summary.reverted()
                                note.text="Kept your spelling"
                                resetAction(); display()
                            }
                        }
                        val spaced=(corrected ?: typed)+c
                        if(Composition.supported(spaced)) token.replace(spaced) else token.reset()
                    } else if(change==null && decision !is Decision.Suppress) {
                        if(c=='.') token.reset() else token.append(after.last(),tap?.at(1))
                    }
                    if(!privateMode && token.eligible && token.text.isNotEmpty() && token.text==after.toString()) {
                        val expected=token.text
                        review.add(c,tap,risk,expected,decoder.contenders(),summary) { suggestion ->
                            if(stats!==summary || isDestroyed || !hasWindowFocus() || !board.isAttachedToWindow ||
                                board.touching || after.toString()!=expected || token.text!=expected) return@add false
                            after.clear().append(suggestion.text)
                            token.replace(suggestion.text)
                            decoder.clear()
                            summary.revision(expected,suggestion.text)
                            spellingUndo=true
                            note.text="Sentence adjusted"
                            fix.text="Undo correction"; fix.isEnabled=true
                            undo={
                                review.clear(true)
                                after.clear().append(expected)
                                token.replace(expected); decoder.reject(expected)
                                summary.reverted(); summary.split()
                                note.text="Restored sentence"; resetAction(); display()
                            }
                            display()
                            true
                        }
                    } else review.clear(true)
                    if(before.length>100) before.delete(0,50)
                    if(after.length>Composition.LIMIT*2) after.delete(0,Composition.LIMIT)
                }
            }
            display()
        }
        board.onContact=review::interrupt
        board.literal=privateMode
        if(!privateMode && flag("motion") && ProfileStore.current!=null) replayMotion=LiveMotion(this).also { it.enable(true) }
        board.posture={ replayMotion?.posture() ?: 0 }
        root.put(keyboardSurface(board))
    }

    override fun touchMap(p:Profile,returnTo:Trial?) {
        page("Your touch map","Each line shows the shift from a key’s center to your learned aim. These are learned averages, never a history of your typing.")
        if(returnTo!=null)backAction={trialSummary(returnTo)}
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
        val direction=when {
            p.bias.x<-.08 -> "left of center"
            p.bias.x>.08 -> "right of center"
            else -> "near the center"
        }
        c.put(label("Your taps usually land $direction.",18,ink,true),top=10)
        c.put(label("Touch position   ·   $mode",17,ink,true),top=12)
        c.put(label("Shared offset  %+.0f%% across, %+.0f%% down".format(p.bias.x*100,p.bias.y*100),16,dim),top=10)
        c.put(label(if(p.window>0) "Repeat timing base   ·   ${p.window} ms" else "Using standard repeat protection.",16,dim),top=8)
        c.put(label("Feedback updates   ·   ${p.learning.updates}",16,dim),top=8)
        if(returnTo!=null) body.put(action("Back to results",true) { trialSummary(returnTo) },top=16)
        else body.put(action("Done",true) { home() },top=16)
    }

    private fun advanced() {
        page("Advanced options","The keyboard works automatically. Only change these if you need to.")
        body.tag="advanced"
        backAction={settings()}
        fun toggle(parent: LinearLayout, name: String, key: String, initial: Boolean) {
            parent.put(Switch(this).apply {
                text = name; textSize=16f; setTextColor(Color.parseColor(ink))
                isChecked=flag(key,initial)
                setOnCheckedChangeListener { _,value -> prefs.edit().putBoolean(key,value).apply() }
            },56)
        }
        val c=card()
        toggle(c,"Automatic spelling","words",true)
        toggle(c,"Review sentences on pause","pauseReview",true)
        toggle(c,"Extra paragraph review","flow",true)
        toggle(c,"Offline grammar with Qwen","grammar",true)
        toggle(c,"Match pauses to my pace","adaptivePause",true)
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

        toggle(c,"Adapt holds and cursor to my fit","adaptiveGestures",true)
        toggle(c,"Light taps • override hold requirement","light",false)
        toggle(c,"Hold letters for 200 ms","dwell",false)

        val adaptive=card()
        adaptive.put(label("Personalization",20,ink,true))
        toggle(adaptive,"Learn from feedback","learn",false)
        adaptive.put(label("Learns from repeated calibration errors, sentence changes you undo, restored taps and repeated manual corrections. Saves adjustments without words. Undo also protects a restored spelling until the keyboard closes or you switch fields. Turn off to use calibration alone.",15,dim))
        val changes=ProfileStore.current?.learning?.updates ?: 0
        adaptive.put(label("Saved feedback   ·   $changes",16,blue,true),top=12)
        if(changes>0) adaptive.put(action("Forget feedback") {
            val p=ProfileStore.current ?: return@action
            ProfileStore.save(this,p.copy(learning=Learning())) { ok ->
                if(ok) advanced() else message("Could not clear feedback")
            }
        },top=10)
        toggle(adaptive,"Motion guard (beta)","motion",false)
        adaptive.put(label("After calibration, compares motion during a tap with finger movement. Movement reduces automatic corrections. Samples expire in under a second. Private mode stops the sensors.",15,dim))
        ProfileStore.current?.let { p -> body.put(action("Touch map") { touchMap(p) },top=12) }
        body.put(action("Compare typing errors") { replay() },top=10)
        body.put(action("Measure phone motion") { movement() },top=10)
        body.put(action("Typing check") { tryTyping() },top=10)
        body.put(action("Word list credits") {
            page("Word list credits","English frequency data adapted from wordfreq.")
            body.put(label(assets.open("phosphor-license.txt").bufferedReader().use{it.readText()},14,dim),top=14)
            val credits=assets.open("english.txt").bufferedReader().useLines { lines ->
                lines.takeWhile { it.startsWith("#") }.joinToString("\n") { it.removePrefix("# ") }
            }
            body.put(label(credits,15,dim),top=16)
            body.put(label("Local ranking uses llama.cpp b5046 and optional Qwen2.5 0.5B or 1.5B Instruct (Apache 2.0).",16,ink,true),top=16)
            body.put(label(assets.open("llama-license.txt").bufferedReader().use { it.readText() },14,dim),top=10)
        },top=10)
        modelOptions()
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
        field("Phone number",InputType.TYPE_CLASS_PHONE)
        field("Signed decimal",InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        field("Date and time",InputType.TYPE_CLASS_DATETIME)
        field("Email address",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        field("Web address",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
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
        val restore=action("Restore V3.1") {}
        pane.put(restore,44,top=6)
        var restored=false
        val detail=label("",14,dim)
        val slider=SeekBar(this).apply { contentDescription="Inspect contact" }
        body.put(detail,top=10); body.put(slider,42)
        fun inspect(index:Int) {
            val f=session.frames.getOrNull(index)
            val d=if(restored) f?.adaptive else f?.aim
            restore.visibility=if(restored || f?.aim?.output!=f?.adaptive?.output) View.VISIBLE else View.GONE
            restore.text=if(restored) "Show V3.2" else "Restore V3.1"
            raw.text="Raw     "+(f?.taps ?: "—")
            old.text="V2       "+(f?.baseline ?: "—")
            updated.text=(if(restored) "V3.1   " else "V3.2   ")+(d?.output ?: "—")
            detail.text=if(f==null || d==null) "Type naturally. Drag the slider to inspect earlier decisions." else buildString {
                append("Tap ${index+1} / ${session.frames.size}   ·   ${d.reason}")
                if(!restored) append("   ·   ${f.elapsedUs} µs")
                if(d.tree!=null) {
                    append("\nGap ${d.gap?.toString() ?: "—"} ms   ·   Offset %.2f keys".format(d.offset))
                    append("\nExtra scores   Tree %.2f   GRU %.2f".format(d.tree,d.gru))
                    if(d.reason=="Word repair") append("\nBefore repair   ${d.runner}")
                    else append("\nAlternative   ${d.runner ?: "—"}   ·   Margin %.2f".format(d.margin))
                }
            }
        }
        restore.setOnClickListener {
            restored=!restored
            inspect(slider.progress)
        }
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b:SeekBar?,i:Int,user:Boolean) { if(user) inspect(i) }
            override fun onStartTrackingTouch(b:SeekBar?) {}
            override fun onStopTrackingTouch(b:SeekBar?) {}
        })
        val actions=stack(true)
        val submit=action("Next",true) {}
        fun paint() {
            if(session.frames.isEmpty()) restored=false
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
                val errors=scores.fold(LabErrors()) { total,s -> total+s.aim }
                c.put(label("V3.2     ${errors.total} edits",24,teal,true),top=10)
                c.put(label("Raw  ${scores.sumOf { it.raw }}     V2  ${scores.sumOf { it.v2 }}     V3  ${scores.sumOf { it.v3 }}     V3.1  ${scores.sumOf { it.adaptive.total }}",16,ink,true),top=8)
                c.put(label("V3.2 had ${errors.extra} extra, ${errors.missing} missing and ${errors.wrong} wrong characters.",16,dim),top=8)
                c.put(label("Backspaces in submitted samples   ${scores.sumOf { it.undoCount }}",15,dim),top=6)
                c.put(label("Raw  /  V2  /  V3  /  V3.1  /  V3.2",16,ink,true),top=16)
                scores.forEachIndexed { i,s ->
                    c.put(label("${session.prompts[i]}     ·     ${s.raw}  /  ${s.v2}  /  ${s.v3}  /  ${s.adaptive.total}  /  ${s.aim.total}",16,dim),top=10)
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
        root.put(keyboardSurface(board))
        paint()
    }

    override fun trialScreen(personal:Boolean) {
        val root=if(personal) page()
            else page("Test my typing","Copy each sample once. Extra taps are fine. Tap Next when you’re done.")
        val base=ProfileStore.current?.ready() ?: starter
        val session=Trial(if(flag("learn")) base else base.copy(learning=Learning()),options(),
            if(flag("words",true)) OfflineWords.model else null,personal,adaptiveLength=personal)
        trial=session
        val input=mutableListOf<Contact>()
        if(personal){
            header("Your touch")
            backAction={
                if(input.isEmpty() && session.index==0)personalize()
                else AlertDialog.Builder(this).setTitle("Leave practice?").setMessage("These temporary samples will be discarded. Your saved fit won’t change.")
                    .setNegativeButton("Stay",null).setPositiveButton("Leave"){_,_->personalize()}.show()
            }
        }
        var stream=session.stream()
        val status=label("",15,blue,true)
        val prompt=label("",30,ink,true).apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=session.prompts.size }
        val raw=label("",17,dim)
        val output=label("",24,teal,true)
        val box=card()
        box.put(status)
        box.put(progress,10,top=6)
        box.put(prompt,top=6)
        if(!personal)box.put(label("Your taps",14,dim,true),top=10)
        if(!personal)box.put(raw)
        val outputTitle=label("With SteadyTouch",14,teal,true)
        if(!personal)box.put(outputTitle,top=10)
        box.put(output,top=10)
        if(personal){
            output.background=round(white,16);output.setTextColor(Color.parseColor(ink));output.pad(13)
            output.hint="Type here";output.textSize=21f;output.setHintTextColor(Color.parseColor(dim))
            body.put(label("Copy the line. Extra taps are fine. Tap Next when you’re ready.",16,dim),top=14)
        }
        if(!personal)body.put(label("Only these samples are measured. Nothing is saved unless you choose to apply a better profile.",14,dim),top=10)
        val bar=stack(true)
        bar.pad(6,4)
        val next=action("Next",true) {}
        var renderedLine = -1
        fun render():ResultLine {
            val n=session.index
            status.text=(if(n<session.trainCount) "Learning" else "Checking")+ "   ·   ${n+1} of ${session.prompts.size}"
            if(personal) {
                status.text=if(n<session.trainCount) "Learning your touch   ·   ${n+1} of up to 4"
                    else "Checking new samples   ·   ${n+1-session.trainCount} of 3"
                outputTitle.text=when {
                    session.candidate!=null -> "Your new touch map"
                    session.preview!=null -> "Filtering with your practice so far"
                    else -> "Live filtering"
                }
            }
            if(personal && renderedLine!=n){
                renderedLine=n
                box.background=round(if(n<session.trainCount)"#D6F0FF" else "#FFEECF",24)
                prompt.arrive(7)
            }
            progress.max=session.prompts.size
            progress.progress=n+1
            prompt.text=session.prompts[n]
            val result=stream.result()
            raw.text=input.takeLast(22).joinToString("") { it.key.toString() }.ifEmpty { "—" }
            output.text=if(personal)input.takeLast(22).joinToString(""){it.key.toString()} else result.output.takeLast(22).ifEmpty { "—" }
            next.isEnabled=input.isNotEmpty()
            next.alpha=if(next.isEnabled)1f else .45f
            next.text=if(n==session.prompts.lastIndex) "See results" else "Next"
            return result
        }
        bar.put(action("Start over") { input.clear(); stream=session.stream(); render() },54,1f)
        bar.put(next,54,1.4f)
        val pause=action("Pause") {
            replayMotion?.enable(false)
            AlertDialog.Builder(this).setTitle("Take a break")
                .setMessage("Your place is kept while this screen is open.")
                .setPositiveButton("Continue",null)
                .setOnDismissListener {
                    if(next.isAttachedToWindow) replayMotion?.enable(flag("motion") && !flag("private"))
                }.show()
        }
        bar.put(pause,54,1f)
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
                    input+=Contact(if(key=="space") ' ' else key.first().lowercaseChar(),tap,replayMotion?.risk(tap) ?: 0.0)
                    val start=System.nanoTime()
                    stream.push(input.last())
                    session.latency+=(System.nanoTime()-start)/1000
                    board.ignored=render().skipped>before.skipped
                }
            }
        }
        board.posture={ replayMotion?.posture() ?: 0 }
        board.literal=flag("private")
        root.put(bar); root.put(keyboardSurface(board)); render()
    }

    private fun trialSummary(session:Trial) {
        if(session.personal){
            val root=page("Your fit")
            val better=session.canSave
            val art=if(better)Illustration.SUCCESS else Illustration.DOODLE
            body.put(KeyArt(this,art).apply{
                background=round(if(better)"#FF7163" else yellow,28);clipToOutline=true
                arrive(22,30,.74f,510)
            },188,top=20)
            body.put(title(if(better)"A better fit." else "Keep your current fit."),top=20)
            val checks=session.validation
            val delta=checks.sumOf{it.current-it.candidate}
            val copy=when{
                better->"The new fit needed $delta fewer "+(if(delta==1)"edit" else "edits")+" across three check lines and kept the double letters."
                session.candidate==null->"There weren’t enough clear taps to learn a new fit. Your existing settings are unchanged."
                else->"The new fit didn’t consistently improve your typing on these lines. Nothing has changed."
            }
            body.put(label(copy,17,dim),top=12)
            body.put(if(better)info("Save on this phone?","Only the touch profile is saved. This replaces any previous fit and its feedback.")
                else info("Try again anytime","You can revisit Personalize from Home."),top=16)
            body.put(action("Try a personalized layout"){
                comfort(session.candidate ?: session.base,session.backspaces){trialSummary(session)}
            },top=12)
            backAction={afterFit()}
            if(session.candidate!=null){
                body.put(link("Preview touch map"){touchMap(session.candidate!!,session)},top=8)
                body.put(link("Try my own text"){freeTouch(session)})
            }
            if(better){
                var saving=false
                footer(root,"Use this fit",{
                    if(!saving){
                        saving=true
                        ProfileStore.save(this,session.confirmedProfile(flag("learn") && !flag("private"))!!){ok->
                            saving=false
                            if(root.isAttachedToWindow)if(ok)afterFit()else message("Could not save profile")
                        }
                    }
                },"Keep current fit"){if(!saving)afterFit()}
            }else footer(root,if(introducing)"Continue to setup" else "Done",{afterFit()},"Try again"){trialScreen(true)}
            return
        }
        page("Your results","We checked the last three samples separately. Fewer edits to match the prompt is better.")
        trial=session
        val check=session.validation
        val box=card()
        box.put(label("Across ${check.sumOf { it.length }} target characters",16,dim,true))
        box.put(label("Your taps     ${check.sumOf { it.raw }} edits",18,ink),top=12)
        if(!session.personal) box.put(label("Old filter     ${check.sumOf { it.prior }} edits",18,ink),top=8)
        box.put(label("Current profile     ${check.sumOf { it.current }} edits",18,ink),top=8)
        box.put(label("New profile     ${check.sumOf { it.candidate }} edits",20,teal,true),top=8)
        box.put(label("Grouped ${check.sumOf { it.filtered }} contacts. This counts decisions, not confirmed mistakes.",15,dim),top=12)
        if(session.personal && session.candidate!=null) {
            box.put(label("Both profiles used the same taps and typing settings. Try your own text to compare without a dictionary.",15,dim),top=10)
            body.put(action("Try my own text") { freeTouch(session) },top=12)
        }
        if(session.candidate!=null && session.personal)
            body.put(action("Preview touch map") { touchMap(session.candidate!!,session) },top=10)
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
                ProfileStore.save(this,session.confirmedProfile(flag("learn") && !flag("private"))!!) { ok ->
                    if(save.isAttachedToWindow) {
                        if(ok) {
                            if(flag("haptic",true)) save.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            practice()
                        } else { save.isEnabled=true; message("Could not save profile") }
                    }
                }
            }
            body.put(save,top=14)
        }
        body.put(action("Try again") { trialScreen(session.personal) },top=12)
        body.put(action("Try the keyboard") { practice() },top=8)
    }

    private fun freeTouch(session:Trial) {
        val p=session.candidate ?: return
        val root=page("Try your touch map","Type made-up names or random letters. Both profiles get the same taps. No dictionary is used.")
        backAction={trialSummary(session)}
        val box=card()
        val output=label("",26,teal,true).apply { accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val old=label("",18,ink)
        val raw=label("",17,dim)
        val summary=label("",15,dim)
        box.put(label("New touch map",15,teal,true))
        box.put(output,top=4)
        box.put(label("Current profile",15,ink,true),top=14)
        box.put(old,top=4)
        box.put(label("Raw taps",15,dim,true),top=14)
        box.put(raw,top=4)
        body.put(summary,top=12)
        val input=mutableListOf<Contact>()
        var baseline=ContactStream(session.base,session.opts,null,unified=true)
        var candidate=ContactStream(p,session.opts,null,unified=true)
        fun draw() {
            val line=candidate.result()
            output.text=line.output.takeLast(42).ifEmpty { "—" }
            old.text=baseline.result().output.takeLast(42).ifEmpty { "—" }
            raw.text=input.takeLast(42).joinToString("") { it.key.toString() }.ifEmpty { "—" }
            summary.text="${input.size} taps   ·   ${line.skipped} grouped   ·   Temporary preview"
        }
        fun replay() {
            baseline=ContactStream(session.base,session.opts,null,unified=true)
            candidate=ContactStream(p,session.opts,null,unified=true)
            input.forEach { baseline.push(it); candidate.push(it) }
            draw()
        }
        val bar=stack(true)
        bar.put(action("Clear") { input.clear(); replay() },54,1f)
        bar.put(action("Back to results",true) { trialSummary(session) },54,1.5f)
        root.put(bar)
        root.put(keyboardSurface(Board(this) { key,tap ->
            when {
                key=="⌫" -> { if(input.isNotEmpty()) input.removeAt(input.lastIndex); replay() }
                input.size>=96 -> message("Clear to start a new sample.")
                tap!=null || key=="space" -> {
                    val c=Contact(tap?.key ?: ' ',tap)
                    input+=c
                    baseline.push(c)
                    candidate.push(c)
                    draw()
                }
            }
        }))
        draw()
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
        root.put(keyboardSurface(board))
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
                        if(ok) {
                            if(flag("haptic",true)) save.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            practice()
                        } else { save.isEnabled=true; message("Could not save. Please try again.") }
                    }
                }
            }
            c.put(save,top=20)
        } else c.put(action("Try the keyboard",true) { practice() },top=18)
        body.put(action("Keep current settings") { home() },top=14)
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
        var stream=ContactStream(p,opts,words,unified=true)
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
            ticket++; stream=ContactStream(p,opts,words,unified=true)
            frames.clear(); contacts.clear(); plot.reset(); display(0); compare.text=""
        }
        board=Board(this) { key,t ->
            if(key=="⌫") {
                if(contacts.isNotEmpty()) {
                    ticket++; contacts.removeAt(contacts.lastIndex); frames.removeAt(frames.lastIndex)
                    plot.pop(); stream=ContactStream(p,opts,words,unified=true); contacts.forEach(stream::push)
                    display(contacts.size); compare.text=""
                }
            } else if(t!=null || key=="space") {
                add(Contact(t?.key ?: ' ',t,replayMotion?.risk(t) ?: 0.0),if(t!=null) board.practicePath() else emptyList())
            }
        }
        board.capturePath=true
        val bar=stack(true)
        bar.put(action("Clear") { reset() },54,1f)
        bar.put(action("Compare") {
            if(contacts.isNotEmpty()) {
                ticket++; display(contacts.size)
                val temp=contacts.toList()
                fun line(o:Options,old:Boolean=false)=replayContacts(temp,p,o,words,old,unified=!old).output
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
                    replayContacts(temp.map { it.copy(motion=0.0,tap=it.tap?.copy(posture=0)) },p,opts,words,unified=true).output else ""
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
        root.put(bar); root.put(keyboardSurface(board))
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
