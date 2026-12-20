package dev.steadytouch

import android.app.*
import android.content.*
import android.content.pm.ApplicationInfo
import android.graphics.*
import android.provider.Settings
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*

/** Navigation and presentation only. Practice, fitting and input stay with their original owners. */
abstract class KeypopActivity : Activity() {
    protected lateinit var body:LinearLayout
    protected var atHome=false
    protected val imm get()=getSystemService(InputMethodManager::class.java)
    protected val enabled get()=imm.enabledInputMethodList.any { it.packageName==packageName }
    protected val selected get()=Settings.Secure.getString(contentResolver,Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$packageName/")==true
    protected val debugBuild get()=applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE!=0
    protected abstract fun page(title:String="",sub:String="",main:Boolean=false):LinearLayout
    protected abstract fun practice()
    protected abstract fun trialScreen(personal:Boolean=false)
    protected abstract fun settings()
    protected abstract fun touchMap(p:Profile,returnTo:Trial?=null)
    protected var backAction:(()->Unit)?=null
    protected var introducing=false
    private var currentSetup:Boolean?=null
    private var lastSelection=false
    /** The keyboard surface on the current page, padded for the navigation bar instead of the page. */
    protected var dockedKeyboard:View?=null
    protected fun enterPage(){
        currentSetup=null
        backAction=null
        dockedKeyboard=null
    }
    /** The IME's own look for in-app keyboards: rounded top, tool row, keys and colour under the navigation bar. */
    protected fun keyboardSurface(board:Board,status:String=if(flag("private"))"Private mode" else "SteadyTouch on"):LinearLayout{
        val style=silk
        val surface=stack().apply{
            background=round(style.base,35).apply{
                val r=dp(35).toFloat()
                cornerRadii=floatArrayOf(r,r,r,r,0f,0f,0f,0f)
            }
        }
        val controls=stack(true).apply{pad(10,0)}
        val size=dp(48)
        controls.addView(silkButton(R.drawable.silk_squares_four_fill,"Keyboard settings",true){settings()},size,size)
        controls.put(label(status,15,style.text).apply{
            gravity=Gravity.CENTER
            typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        },weight=1f)
        controls.addView(silkButton(R.drawable.silk_arrows_out_line_vertical_bold,"Keyboard size"){keyboardSize()},size,size)
        surface.put(controls,64)
        surface.put(board)
        dockedKeyboard=surface
        if(android.os.Build.VERSION.SDK_INT>=30){
            val lightBars=android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if(Color.luminance(Color.parseColor(style.base))<.5f)0 else lightBars,lightBars)
        }
        window.decorView.post{window.decorView.requestApplyInsets()}
        return surface
    }
    protected fun startFlow(){
        // A launch with the extra intro=true replays onboarding without clearing saved data.
        if(intent?.getBooleanExtra("intro",false)==true)welcome()
        else if(flag("keypopStarted") || selected)home() else welcome()
    }
    protected fun refreshFlow(){
        if(currentSetup!=null && (selected||currentSetup!=enabled)) setup()
        else if(atHome && selected!=lastSelection)home()
    }
    protected fun goBack(){
        val action=backAction
        when{
            action!=null->action()
            atHome->finish()
            else->home()
        }
    }
    protected fun header(name:String,right:View?=null){
        body.put(stack(true).apply{
            addView(icon(R.drawable.silk_arrow_uup_left_regular,light,"Back"){goBack()},dp(48),dp(48))
            put(label(name,17,ink,true).apply{gravity=Gravity.CENTER},weight=1f)
            if(right!=null)addView(right)else addView(Space(this@KeypopActivity),dp(48),1)
        })
    }
    protected fun footer(root:LinearLayout,primary:String,run:()->Unit,other:String="",secondary:()->Unit={}){
        root.put(stack().apply {
            pad(20,7)
            put(action(primary,true,run),58)
            if(other.isNotEmpty())put(link(other,secondary),50,top=2)
        })
    }
    protected fun welcome(){
        introducing=true
        val root=page()
        backAction={if(flag("keypopStarted"))home()else finish()}
        root.background=android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xffff9074.toInt(),0xffffd6b8.toInt(),Color.WHITE,Color.WHITE)
        )
        body.pad(0,0)
        body.put(wordmark(),54)
        body.put(KeyArt(this,Illustration.REPAIR),if(resources.configuration.screenHeightDp<720)210 else 265)
        val sheet=stack().apply {
            background=round(white,36).apply{
                val r=dp(36).toFloat()
                cornerRadii=floatArrayOf(r,r,r,r,0f,0f,0f,0f)
            }
            pad(24,22)
            put(progressPills(0))
            put(title("Shaky taps in.\nClear words out.",40),top=22)
            put(label("SteadyTouch reads every tap, the whole sentence and the paragraph around it, and fixes your words as you type. Any change can be undone.",17,dim),top=14)
            put(action("See it in action",true){showcase()},58,top=20)
            put(link("Try it myself"){practice()})
            put(link("Skip to setup"){setup()})
        }
        body.put(sheet,top=8)
        sheet.arrive(115,60,1f,620)
        // Fill the area beneath the curved sheet on tall devices.
        root.post{
            if(root.isAttachedToWindow){
                val free=(root.height-root.paddingTop-root.paddingBottom-body.height).coerceAtLeast(0)
                val art=body.getChildAt(1)
                if(free>0)art.layoutParams=art.layoutParams.apply{height+=free}
            }
        }
    }
    protected fun showcase(index:Int=0){
        val root=page()
        val tour=introducing
        backAction={if(index>0)showcase(index-1) else if(tour)welcome() else home()}
        header("See it work",link("Skip"){if(tour)trust() else home()})
        if(tour)body.put(progressPills(1),top=13)
        val scene=demoScenes[index]
        body.put(label(scene.eyebrow,13,dim,true),top=14)
        body.put(title(scene.title,30),top=6)
        body.put(label(scene.caption,16,dim),top=8)
        val board=Board(this,editor=true){_,_->}.apply{
            isEnabled=false
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        val demo=FlowDemo(this,scene){ch,down->board.showPress(ch,down)}.apply{arrive(18,80)}
        body.put(demo,210,top=14)
        // Give the pad whatever height is left above the keyboard on this screen.
        (body.parent as View).addOnLayoutChangeListener{scroll,_,_,_,_,_,_,_,_->
            val spare=scroll.height-body.height
            val height=(demo.height+spare).coerceIn(dp(170),dp(320))
            if(kotlin.math.abs(height-demo.height)>dp(2))scroll.post{
                demo.layoutParams=demo.layoutParams.apply{this.height=height}
            }
        }
        val last=index==demoScenes.lastIndex
        val bar=stack(true).apply{pad(6,4)}
        bar.put(action("Watch again"){demo.replay()},52,1f)
        bar.put(action(if(last)"Continue" else "Next",true){
            if(!last)showcase(index+1) else if(tour)trust() else home()
        },52,1.25f)
        root.put(bar)
        root.put(keyboardSurface(board))
    }
    protected fun trust(){
        val root=page()
        backAction={showcase(demoScenes.lastIndex)}
        header("Yours alone")
        body.put(progressPills(1),top=13)
        body.put(KeyArt(this,Illustration.SUN).apply{background=wash("#83D6FF","#D4F3FF",28);clipToOutline=true;arrive(30,40,.8f,520)},170,top=20)
        body.put(title("Smart help that\nstays on your phone.",31),top=22)
        fun row(res:Int,color:String,name:String,detail:String,delay:Long){
            body.put(stack(true).apply{
                pad(0,10)
                addView(icon(res,color),dp(43),dp(43))
                put(stack().apply{
                    pad(13,0)
                    put(label(name,17,ink,true))
                    put(label(detail,15,dim),top=3)
                },weight=1f)
                arrive(16,delay)
            },top=6)
        }
        row(R.drawable.silk_shield_check_regular,"#DDF6E6","Works offline","No account and no internet permission. Your typing never leaves the phone.",80)
        row(R.drawable.silk_arrow_counter_clockwise_regular,yellow,"Every fix can be undone","Press Backspace right after a change, or restore a tap that was filtered.",160)
        row(R.drawable.silk_keyboard_regular,pink,"Exact when it matters","Passwords and codes are typed exactly as you tap them.",240)
        footer(root,"Try it myself",{practice()},"Skip to setup"){setup()}
    }
    private fun walkthrough(index:Int=0){
        val root=page()
        backAction={if(introducing)welcome() else home()}
        header("How it works")
        val example=ExampleReplay.entries[index]
        body.put(label("EXAMPLE  ${index+1}  /  ${ExampleReplay.entries.size}",13,dim,true),top=18)
        body.put(title(example.heading,32),top=6)
        body.put(label(example.caption,16,dim),top=12)
        fun panel(name:String,value:String,color:String):TextView{
            val box=stack().apply { background=round(color,24);pad(18,16) }
            box.put(label(name,14,ink,true))
            val line=label(value,23,ink,true)
            box.put(line,top=6)
            body.put(box,top=12)
            return line
        }
        panel("Simulated taps",example.input,"#FFE7A1")
        val result=panel("Keyboard output","Running on this phone…","#C9ECFF")
        result.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        body.put(label("These sample taps run through the standard keyboard model. Your own results may vary.",15,dim),top=14)
        body.put(action(if(index==ExampleReplay.entries.lastIndex)"First example" else "Next example"){
            walkthrough((index+1)%ExampleReplay.entries.size)
        },top=14)
        body.put(link("Personalize first"){personalize()})
        footer(root,"Try it myself",{practice()})
        kotlin.concurrent.thread(name="Example replay",isDaemon=true){
            val output=runCatching{
                val words=OfflineWords.model ?: assets.open("english.txt").bufferedReader().useLines { Words(it) }
                example.run(words).output
            }.getOrNull()
            runOnUiThread{
                if(result.isAttachedToWindow && !isDestroyed){
                    result.text=output ?: "Example unavailable. Try typing instead."
                    result.arrive(5,0,1f,240)
                }
            }
        }
    }
    protected fun home(){
        lastSelection=selected
        introducing=false
        prefs.edit().putBoolean("keypopStarted",true).apply()
        page(main=true)
        body.put(stack(true).apply {
            put(wordmark().apply{gravity=Gravity.START or Gravity.CENTER_VERTICAL},weight=1f)
            addView(icon(R.drawable.silk_shield_check_regular,light,"Privacy and help"){settings()},dp(48),dp(48))
        })
        val privateMode=flag("private")
        val fit=ProfileStore.current
        val hero=FrameLayout(this).apply{
            background=wash("#83D6FF","#D4F3FF",30);clipToOutline=true
            addView(KeyArt(this@KeypopActivity,Illustration.SUN),-1,dp(192))
        }
        hero.addView(stack().apply{
            pad(20)
            put(title(when{!lastSelection->"Finish setup.";privateMode->"Private mode";else->"Ready to type."},30))
            put(label(when{!lastSelection->"Use SteadyTouch in your apps.";privateMode->"Typing help is off.";fit!=null->"Your personal fit is on.";else->"You’re using the standard fit."},16,"#17364A"),top=12)
        },FrameLayout.LayoutParams((resources.displayMetrics.widthPixels*.61f).toInt(),-2))
        hero.minimumHeight=dp(192)
        body.put(hero,top=20)
        if(!lastSelection)body.put(action("Set up keyboard",true){setup()},56,top=14)
        if(privateMode)body.put(action("Turn help back on",true){prefs.edit().putBoolean("private",false).apply();home()},top=12)
        body.put(Space(this),12)
        body.menuItem(R.drawable.silk_hand_tap_regular,pink,if(fit==null)"Personalize" else "Your touch profile",
            if(fit==null)"Learn where your taps land" else "Review or change your fit"){if(fit==null)personalize() else profile(fit)}
        if(lastSelection)body.menuItem(R.drawable.silk_keyboard_regular,yellow,"Try the keyboard","Write a paragraph"){messagePreview(true)}
        body.menuItem(R.drawable.silk_hand_tap_regular,sky,"Touch replay","Compare taps and corrections"){practice()}
        body.menuItem(R.drawable.silk_waveform_bold,coral,"Watch how it works","Live sentence and paragraph repair"){showcase()}
        body.menuItem(R.drawable.silk_waveform_bold,yellow,"See an example","Replay sample taps offline"){walkthrough()}
        body.menuItem(R.drawable.silk_arrows_out_line_vertical_bold,sky,"Keyboard size"){keyboardSize()}
        body.menuItem(R.drawable.silk_shield_check_regular,"#FFC394","Privacy & help"){settings()}
        body.menuItem(R.drawable.silk_chat_circle_dots_regular,coral,"Try in a message","Preview without sending"){messagePreview()}
    }
    private fun messagePreview(paragraph:Boolean=false){
        val root=page()
        header(if(paragraph)"Try the keyboard" else "Messages")
        if(paragraph)body.put(label("Start a new line to keep the same thought. Leave a blank line to start a new paragraph.",16,dim),top=12)
        else
            body.put(label("When can we meet?",19).apply{background=round(light,22);pad(16)},top=28)
        val field=EditText(this).apply{
            hint=if(paragraph)"Start writing…" else "Type a reply";textSize=20f
            gravity=Gravity.TOP or Gravity.START
            if(paragraph)privateImeOptions="dev.steadytouch.draft"
            if(paragraph)minLines=if(resources.configuration.screenHeightDp<640)3 else 5
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines=if(paragraph)maxOf(3,((resources.configuration.screenHeightDp-keyboardFit.pitch*4-keyboardFit.lift-310)/27).coerceAtMost(10)) else 4;isSaveEnabled=false;importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            setTextColor(Color.parseColor(ink));background=round(white,20).apply{setStroke(dp(2),0xffd6dce7.toInt())};pad(16)
        }
        body.put(field,top=16)
        body.put(label("Practice only. Nothing is sent. Use fictional text.",15,dim),top=16)
        if(paragraph && debugBuild)body.tag="draft"
        if(paragraph)body.put(link("Clear draft"){
            field.text.clear()
            imm.restartInput(field)
            field.requestFocus()
            imm.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT)
        })
        if(!selected){
            field.showSoftInputOnFocus=false
            field.requestFocus()
            body.put(label("Gesture practice · corrections are off. Hold Space and slide, or hold a vowel for accents.",15,dim),top=6)
            body.put(action("Set up keyboard"){setup()},50,top=8)
            root.put(gesturePractice(field))
        }
        else field.post{if(field.isAttachedToWindow){field.requestFocus();imm.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT)}}
    }
    /** A local editor for learning gestures before switching system keyboards. */
    private fun gesturePractice(field:EditText):LinearLayout {
        val surface=stack()
        val choices=stack(true).apply{pad(4,0)}
        fun putText(s:String){
            val a=minOf(field.selectionStart,field.selectionEnd).coerceAtLeast(0)
            val b=maxOf(field.selectionStart,field.selectionEnd).coerceAtLeast(0)
            field.text.replace(a,b,s)
            field.setSelection(a+s.length)
        }
        fun move(x:Int,y:Int,select:Boolean){
            val layout=field.layout ?: return
            val text=field.text
            when{
                x<0 -> android.text.Selection.moveLeft(text,layout)
                x>0 -> android.text.Selection.moveRight(text,layout)
                y<0 -> android.text.Selection.moveUp(text,layout)
                else -> android.text.Selection.moveDown(text,layout)
            }
        }
        fun options(chars:String){
            choices.removeAllViews()
            val scroll=HorizontalScrollView(this)
            val row=stack(true)
            chars.forEach{ch->
                row.addView(action(ch.toString()){
                    putText(ch.toString())
                    choices.removeAllViews()
                }.apply{pad(0)},dp(53),dp(48))
            }
            scroll.addView(row)
            choices.put(scroll,50,1f)
            choices.addView(icon(R.drawable.silk_x_regular,light,"Cancel"){choices.removeAllViews()},dp(48),dp(48))
        }
        val board=Board(this,editor=true){key,_->
            choices.removeAllViews()
            when(key){
                "←" -> move(-1,0,false)
                "→" -> move(1,0,false)
                "space" -> putText(" ")
                "↵" -> putText("\n")
                "Emoji" -> {
                    listOf("😀","🙂","😄","👏","👍","❤️").forEach{item->
                        choices.put(action(item){putText(item)}.apply{pad(0)},48,1f)
                    }
                }
                "Switch"->imm.showInputMethodPicker()
                "⌫"->field.onKeyDown(KeyEvent.KEYCODE_DEL,KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DEL))
                else->if(key.length==1)putText(key)
            }
        }
        board.onPalette=::options
        board.onMove=::move
        board.canRepeat={field.selectionStart>0}
        surface.put(choices,54)
        surface.put(keyboardSurface(board))
        return surface
    }
    protected fun personalize(){
        val root=page()
        if(introducing)backAction={welcome()}
        header("Personalize")
        if(introducing)body.put(progressPills(2),top=16)
        body.put(KeyArt(this,Illustration.TOUCH).apply{background=wash("#FFD8DE","#FF98B3");clipToOutline=true},184,top=18)
        body.put(title("Make it yours."),top=20)
        body.put(label("Copy 3 or 4 short lines so we can learn where your taps land. Then try 3 more to check the fit.",17,dim),top=10)
        body.put(info("Go at your own pace","Extra taps are fine. Pause anytime. You choose whether to save the new fit."),top=16)
        footer(root,"Learn my touch",{trialScreen(true)},"Maybe later"){afterFit()}
    }
    protected fun afterFit(){if(introducing)setup() else home()}
    private fun profile(p:Profile){
        page()
        header("Your profile")
        body.put(KeyArt(this,Illustration.TOUCH).apply{background=wash("#FFD5E2","#FFA2BA");clipToOutline=true},190,top=18)
        body.put(title("Your personal fit."),top=20)
        body.put(label("The letters stay in place. Your profile changes how the keyboard reads your taps.",17,dim),top=10)
        body.menuItem(R.drawable.silk_hand_tap_regular,sky,"Learn my touch again"){personalize()}
        body.menuItem(R.drawable.silk_arrows_out_line_vertical_bold,sky,"Find a comfortable layout"){comfort(p){profile(p)}}
        body.menuItem(R.drawable.silk_waveform_bold,yellow,"Your touch map"){touchMap(p)}
        if(ProfileStore.hasBackup(this))body.menuItem(R.drawable.silk_arrow_counter_clockwise_regular,yellow,"Restore previous fit"){
            AlertDialog.Builder(this).setTitle("Restore previous fit?").setMessage("This replaces your current calibration and feedback.")
                .setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->
                    ProfileStore.rollback(this){if(!isDestroyed)if(it)home() else toast("Could not restore your profile")}
                }.show()
        }
        body.menuItem(R.drawable.silk_trash_regular,pink,"Delete touch profile"){
            AlertDialog.Builder(this).setTitle("Delete your fit?").setMessage("The keyboard will return to its standard settings for aim and repeats.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->
                    ProfileStore.save(this,null){if(!isDestroyed)if(it)home() else toast("Could not delete your profile")}
                }.show()
        }
    }
    private fun toast(text:String)=Toast.makeText(this,text,Toast.LENGTH_SHORT).show()
    protected fun setup(){
        if(selected){ready();return}
        val pick=enabled
        val root=page()
        currentSetup=pick
        backAction={if(introducing)welcome()else home()}
        header("Keyboard setup")
        body.put(progressPills(3),top=17)
        val example=stack().apply {
            background=round(if(pick)"#FFE2EA" else "#D7EEFF",26);pad(16,24)
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            if(pick)put(label("Other keyboard",17,dim).apply{background=round(white,20);pad(16);arrive(18,40)},56)
            put(stack(true).apply{
                background=round(white,20);pad(15,0)
                put(label("SteadyTouch",18,ink,true),weight=1f)
                if(pick)addView(icon(R.drawable.silk_check_bold,white),dp(46),dp(46))
                else addView(Switch(this@KeypopActivity).apply{isChecked=true;isClickable=false;isFocusable=false})
                arrive(20,120)
            },63,top=if(pick)10 else 0)
        }
        body.put(example,top=22)
        body.put(title(if(pick)"Choose SteadyTouch." else "Turn on SteadyTouch.",32),top=23)
        body.put(label(if(pick)"Select SteadyTouch in Android’s keyboard picker." else "Turn on SteadyTouch in Android settings, then come back here.",17,dim),top=10)
        body.put(if(pick)info("You can switch back","Your other keyboards stay installed. Use the keyboard switcher anytime.")
            else info("About Android’s warning","Android warns that keyboards can read what you type. SteadyTouch processes typing on this phone."),top=19)
        footer(root,if(pick)"Choose keyboard" else "Open Android settings",{
            if(selected)ready() else if(enabled)imm.showInputMethodPicker()
            else runCatching{startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))}.onFailure{toast("Open keyboard settings in Android Settings.")}
        },"Set up later"){home()}
    }
    private fun ready(){
        val root=page()
        introducing=false
        prefs.edit().putBoolean("keypopStarted",true).apply()
        body.put(wordmark(),48)
        body.put(progressPills(4),top=16)
        body.put(KeyArt(this,Illustration.SUCCESS).apply{background=round("#FF7265",28);clipToOutline=true;arrive(40,40,.65f,540)},204,top=22)
        body.put(title("You’re ready to type."),top=21)
        body.put(label(if(flag("private"))"Private mode is on. Turn on help from Home to use corrections." else "Open a messaging app and type as usual.",17,dim),top=12)
        body.put(info("Changed your mind?","Press Backspace just after a correction to undo it. Use Restore to bring back a filtered tap."),top=18)
        footer(root,"Done",{home()},"Preview in messages"){messagePreview()}
    }
    protected fun help(){
        page()
        backAction={settings()}
        header("Undo & restore")
        body.put(title("Keep the last word."),top=24)
        body.put(label("Try undoing the change in this example.",17,dim),top=12)
        val sample=label("",29,ink,true).apply{gravity=Gravity.CENTER}
        var original=false
        lateinit var toggle:Button
        fun update(){
            val word=if(original)"meeet" else "meet"
            sample.text=android.text.SpannableString("Let’s $word").apply{setSpan(android.text.style.BackgroundColorSpan(0xffcde4ff.toInt()),6,length,0)}
            toggle.text=if(original)"Redo" else "Undo"
        }
        toggle=action("Undo",true){original=!original;update()}
        update()
        body.put(toggle,50,top=25);body.put(sample,top=13)
        body.put(info("Undo a correction","Press Backspace immediately after a spelling change."),top=23)
        body.put(info("Restore a tap","If an intentional tap disappears, use Restore above the keyboard."),top=13)
    }
    protected fun comfort(profile:Profile?,repairs:Int=0,exit:()->Unit){
        val root=page()
        backAction=exit
        header("Comfort check")
        val current=Comfort(keyboardFit,legend,prefs.getInt("spacing",0))
        var draft=Comfort.propose(current,fitLimits,profile,repairs)
        var index=0
        val lines=List(2){"bring the blue book"}
        val samples=Array(2){StringBuilder()}
        val deletes=IntArray(2)
        val title=title("Start with your layout.",29)
        val detail=label("Copy the line at your own pace. Mistakes are useful here.",16,dim)
        val sample=label(lines.first(),23,ink,true).apply{pad(14);background=round("#D6EFFF",20)}
        val typed=label("Type here",21,dim).apply{pad(12,6);isSaveEnabled=false}
        val score=label("",15,dim)
        body.put(title,top=12);body.put(detail,top=6)
        body.put(sample,top=14);body.put(typed,top=6);body.put(score,top=6)
        val controls=stack(true).apply{pad(8,4)}
        val next=action("Try new layout",true){}
        val swap=action("Keep current"){exit()}
        controls.put(swap,54,1f);controls.put(next,54,1.2f)
        root.put(controls)
        fun render(){
            val raw=samples[index]
            typed.text=raw.toString().ifEmpty{"Type here"}
            typed.setTextColor(Color.parseColor(if(raw.isEmpty())dim else ink))
            next.isEnabled=raw.length>=lines[index].length-2
            next.alpha=if(next.isEnabled)1f else .45f
            fun effort(i:Int)=editDistance(lines[i],samples[i].toString())+deletes[i]
            score.text=when{
                !next.isEnabled -> "Finish the line at your own pace."
                samples.all{it.length>=lines.first().length-2} ->
                    "Errors + backspaces  ·  Current ${effort(0)}   New ${effort(1)}\n"+
                    if(effort(0)<=effort(1))"Your current fit did as well or better." else "Fewer edits with the new fit."
                else -> "Continue when you’re ready."
            }
        }
        val board=Board(this){key,_->
            val raw=samples[index]
            when(key){
                "⌫" -> if(raw.isNotEmpty()){raw.deleteCharAt(raw.lastIndex);deletes[index]++}
                "space" -> if(raw.length<52)raw.append(' ')
                else -> if(key.length==1 && raw.length<52)raw.append(key.lowercase())
            }
            render()
        }
        root.put(keyboardSurface(board))
        fun show(i:Int){
            index=i
            val choice=if(i==0)current else draft
            title.text=if(i==0)"Your current layout." else "How does this feel?"
            sample.text=lines[i]
            detail.text=if(i==0)"Type naturally. You can switch back and forth." else
                "Try the adjusted size and spacing. Your touch profile stays the same."
            board.resize(choice.fit.pitch,choice.letters)
            board.setSpacing(choice.gap)
            board.setPadding(board.paddingLeft,0,board.paddingRight,dp(choice.fit.lift))
            swap.text=if(i==1)"Compare" else "Keep current"
            next.text=if(i==1)"Use new layout" else "Try new layout"
            sample.arrive(8,0,1f,210)
            render()
        }
        swap.setOnClickListener{if(index==1)show(0)else exit()}
        next.setOnClickListener{
            if(index==0){
                if(samples[1].isEmpty()){
                    val count=deletes[0]+editDistance(lines[0],samples[0].toString())
                    draft=Comfort.propose(current,fitLimits,profile,count+repairs)
                    if(draft==current){
                        AlertDialog.Builder(this).setTitle("Your current fit looks good")
                            .setMessage("There’s no clear reason to change size from this line. You can still resize by hand.")
                            .setPositiveButton("Keep current"){_,_->exit()}.setNegativeButton("Try again"){_,_->samples[0].clear();deletes[0]=0;render()}.show()
                        return@setOnClickListener
                    }
                }
                show(1)
            }else{
                saveFit(draft.fit)
                prefs.edit().putInt("legend",draft.letters).putInt("spacing",draft.gap).apply()
                toast("Layout saved")
                exit()
            }
        }
        render()
    }

    private fun savedLayouts(){
        val labels=arrayOf("Left hand","Right hand","Two hands")
        AlertDialog.Builder(this).setTitle("My layouts").setItems(labels){_,i->
            val id="layout$i"
            val dialog=AlertDialog.Builder(this).setTitle(labels[i])
                .setMessage("Save or restore height, position, letter size and spacing. Your touch profile stays the same.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton(if(prefs.contains(id))"Replace" else "Save current"){_,_->
                    prefs.edit().putInt(id,keyboardFit.pitch).putInt(id+"lift",keyboardFit.lift)
                        .putInt(id+"size",legend).putInt(id+"gap",prefs.getInt("spacing",0))
                        .putInt(id+"dock",prefs.getInt("dock",0)).apply()
                    toast("Layout saved")
                }
            if(prefs.contains(id))dialog.setNeutralButton("Restore"){_,_->
                saveFit(fitLimits.fit(prefs.getInt(id,56),prefs.getInt(id+"lift",0)))
                prefs.edit().putInt("legend",prefs.getInt(id+"size",21))
                    .putInt("spacing",prefs.getInt(id+"gap",0)).putInt("dock",prefs.getInt(id+"dock",0)).apply()
                keyboardSize()
            }
            dialog.show()
        }.show()
    }

    protected fun keyboardSize(){
        val root=page()
        header("Keyboard size")
        body.put(title("Make it fit."),top=20)
        body.put(label("Drag the top or bottom edge to change the height. Drag the middle button to move the keyboard up or down.",17,dim),top=12)
        body.put(action("Try a personalized layout",true){comfort(ProfileStore.current){keyboardSize()}},56,top=20)
        body.put(link("Save or restore a layout"){savedLayouts()})
        val host=SilkHost(this)
        val content=stack().apply {
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            background=round(silk.base,28)
            put(Space(this@KeypopActivity),64)
        }
        val board=Board(this,editor=true){_,_->}.apply{isEnabled=false}
        content.put(board)
        host.addView(content,-1,-2)
        host.positionBoard(board,keyboardFit)
        host.addView(SilkResize(this,host,board,{home()},{home()}),FrameLayout.LayoutParams(-1,-1))
        root.put(host)
    }
}
