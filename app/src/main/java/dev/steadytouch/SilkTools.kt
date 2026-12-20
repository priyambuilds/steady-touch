package dev.steadytouch

import android.content.Context
import android.graphics.Color
import android.view.*
import android.widget.*

internal val optionalTools=listOf("Voice","Languages","Glide","Write","GIFs","Translate","Clipboard")
internal fun Context.toolEnabled(tool:String)=tool !in optionalTools || flag("show$tool",true)
internal fun Context.pin()=prefs.getString("pinTool","Keyboards")?.takeIf{toolEnabled(it)} ?: "Keyboards"

internal val pinnedTools=linkedMapOf(
    "Keyboards" to R.drawable.silk_keyboard_regular,
    "Edit text" to R.drawable.silk_text_aa_regular,
    "Emoji" to R.drawable.silk_smiley_regular,
    "Quick phrases" to R.drawable.silk_chat_circle_dots_regular,
    "Languages" to R.drawable.silk_text_aa_regular,
    "Glide" to R.drawable.silk_hand_tap_regular,
    "Write" to R.drawable.silk_sliders_horizontal_regular,
    "Voice" to R.drawable.silk_waveform_bold,
    "Layout" to R.drawable.silk_arrows_out_line_vertical_bold,
    "Appearance" to R.drawable.silk_palette_regular
)

/** A panel in the IME's own surface. The board underneath retains Shift and symbol state. */
internal class SilkTools(
    private val ctx:Context,
    private val host:FrameLayout,
    private val content:LinearLayout,
    private val board:Board,
    private val interrupt:()->Unit,
    private val insert:(String)->Unit,
    private val edit:(Int)->Unit,
    private val restyle:()->Unit,
    private val move:(Int,Int,Boolean)->Unit,
    private val sticker:(String)->Unit,
    private val allowed:()->Boolean
){
    private var voice:Dictation?=null
    private var special=""
    fun characters(chars:String){
        special=chars
        show("Characters")
    }
    private var panel:View?=null
    val open get()=panel!=null
    fun close(){
        panel?.let{
            voice?.cancel()
            voice=null
            host.removeView(it)
            panel=null
            host.positionBoard(board,ctx.keyboardFit)
            board.refreshAppearance()
            content.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            content.getChildAt(1).visibility=View.VISIBLE
            content.alpha=1f
        }
    }

    fun show(name:String="Tools"){
        if(!allowed()||board.touching||!ctx.toolEnabled(name))return
        interrupt()
        board.resetContact()
        close()
        content.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if(name=="Resize"){
            content.getChildAt(1).visibility=View.INVISIBLE
            panel=SilkResize(ctx,host,board,::close,::close)
            host.addView(panel,FrameLayout.LayoutParams(-1,-1))
            return
        }
        val style=ctx.silk
        val surface=ctx.stack().apply{
            isClickable=true
            pad(12,3)
            background=ctx.round(style.base,28)
        }
        panel=surface
        content.alpha=0f
        val first=name=="Tools"
        val top=ctx.stack(true)
        top.addView(ctx.silkButton(if(first)R.drawable.silk_keyboard_regular else R.drawable.silk_arrow_uup_left_regular,
            if(first)"Return to keyboard" else "Back to tools"){if(first)close() else show()},ctx.dp(48),ctx.dp(48))
        top.put(ctx.label(name,17,style.text,true).apply{gravity=Gravity.CENTER},weight=1f)
        top.addView(ctx.silkButton(R.drawable.silk_check_bold,"Done",true){close()},ctx.dp(48),ctx.dp(48))
        surface.put(top,52)
        val scroll=ScrollView(ctx)
        val grid=ctx.stack()
        scroll.addView(grid)
        surface.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        fun tile(label:String,res:Int=0,action:()->Unit)=ctx.action(label,false,action).apply{
            gravity=Gravity.CENTER_VERTICAL or if(res==0) Gravity.CENTER_HORIZONTAL else Gravity.START
            pad(if(res==0)2 else 14,2)
            minWidth=0
            maxLines=1
            setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33aaaaaa),
                ctx.round(style.key,28),null)
            setTextColor(Color.parseColor(style.text))
            if(res!=0){
                val icon=ctx.getDrawable(res)!!.mutate()
                icon.setTint(Color.parseColor(if(style==SilkStyle.DUSK) style.accent else style.muted))
                icon.setBounds(0,0,ctx.dp(21),ctx.dp(21))
                setCompoundDrawablesRelative(icon,null,null,null)
                compoundDrawablePadding=ctx.dp(9)
            }
        }
        fun row(vararg cells:View){
            val r=ctx.stack(true)
            if(cells.all{it.visibility==View.GONE})return
            cells.filter{it.visibility!=View.GONE}.forEachIndexed{i,cell->
                if(i!=0)r.addView(Space(ctx),ctx.dp(7),1)
                r.put(cell, maxOf(48,ctx.pitch-6),1f)
            }
            grid.put(r,top=6)
            r.arrive(9,minOf(3,grid.childCount-1)*24L,.975f,330)
        }
        fun note(text:String){
            grid.put(ctx.label(text,15,style.muted).apply{gravity=Gravity.CENTER;pad(10,4)},top=6)
        }
        fun tool(label:String,id:Int)=tile(label,id){show(label)}.apply{if(!ctx.toolEnabled(label))visibility=View.GONE}
        fun toggle(label:String,key:String,initial:Boolean=false){
            grid.put(Switch(ctx).apply{
                text=label;textSize=16f;setTextColor(Color.parseColor(style.text));pad(14,0)
                background=ctx.round(style.key,22)
                isChecked=ctx.flag(key,initial)
                setOnCheckedChangeListener{_,v->
                    ctx.prefs.edit().putBoolean(key,v).apply()
                    if(key=="numberRow")restyle()
                }
            },50,top=5)
        }
        fun putText(value:String){if(allowed())insert(value)}
        when(name){
            "Tools"->{
                row(tool("Appearance",R.drawable.silk_palette_regular),tool("Resize",R.drawable.silk_arrows_out_line_vertical_bold))
                row(tool("Edit text",R.drawable.silk_text_aa_regular),tool("Quick phrases",R.drawable.silk_chat_circle_dots_regular))
                row(tool("Emoji",R.drawable.silk_smiley_regular),tool("Feedback",R.drawable.silk_waveform_bold))
                row(tool("Layout",R.drawable.silk_keyboard_regular),tool("More tools",R.drawable.silk_squares_four_fill))
            }
            "More tools"->{
                row(tool("Voice",R.drawable.silk_waveform_bold),tool("Languages",R.drawable.silk_text_aa_regular))
                row(tool("Glide",R.drawable.silk_hand_tap_regular),tool("Write",R.drawable.silk_sliders_horizontal_regular))
                row(tool("GIFs",R.drawable.silk_smiley_regular),tool("Translate",R.drawable.silk_chat_circle_dots_regular))
                row(tool("Pin a tool",R.drawable.silk_squares_four_fill),tool("Typing tips",R.drawable.silk_hand_tap_regular))
                row(tool("Clipboard",R.drawable.silk_text_aa_regular),
                    tile("Keyboards",R.drawable.silk_keyboard_regular){close();ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()})
            }
            "Layout"->{
                fun side(label:String,id:Int)=tile(label){
                    ctx.prefs.edit().putInt("dock",id).apply()
                    restyle()
                    close()
                }
                if(ctx.resources.configuration.screenWidthDp>=375)
                    row(side("Left",-1),side("Full",0),side("Right",1))
                else row(side("Full",0))
                if(ctx.resources.configuration.screenHeightDp>=480)
                    row(side("Floating",2),tool("Resize",R.drawable.silk_arrows_out_line_vertical_bold))
                toggle("Number row","numberRow")
                toggle("Capitalize sentences","autoCaps",true)
                toggle("Double Space for a period","periodShortcut")
                toggle("Hold for accents and symbols","longKeys",true)
                toggle("Hold to delete","holdDelete",true)
                toggle("Show letter case","liveCase")
                note("For a personal size trial, open SteadyTouch → Keyboard size.")
            }
            "Pin a tool"->{
                note("Choose the shortcut beside Resize. Keyboard switching stays in More tools.")
                for((label,id) in pinnedTools)if(ctx.toolEnabled(label))row(tile(label,id){
                    ctx.prefs.edit().putString("pinTool",label).apply()
                    restyle()
                    close()
                })
            }
            "Characters"->{
                special.chunked(6).forEach{line->
                    row(*line.map{ch->tile(ch.toString()){
                        if(allowed()){close();insert(ch.toString());board.autoShift(false)}
                    }.apply{setAutoSizeTextTypeUniformWithConfiguration(14,25,1,android.util.TypedValue.COMPLEX_UNIT_SP)}}.toTypedArray())
                }
                note("Tap a character to insert it.")
            }
            "Clipboard"->{
                row(tile("Paste"){if(allowed())edit(android.R.id.paste)},tile("Copy selection"){if(allowed())edit(android.R.id.copy)})
                note("Your editor handles the clipboard. SteadyTouch keeps no clipboard history.")
            }
            "Voice"->{
                val prompt=ctx.label("Tap Start to dictate on this device.",16,style.text).apply{
                    gravity=Gravity.CENTER;isSaveEnabled=false;pad(8)
                    accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
                }
                grid.put(prompt,top=4)
                var ready=""
                val add=tile("Insert"){
                    if(allowed() && ready.isNotEmpty()){close();insert(ready)}
                }.apply{visibility=View.GONE}
                var language=""
                row(*listOf("Auto" to "","EN" to "en-IN","हिन्दी" to "hi-IN","বাংলা" to "bn-IN","ES" to "es-ES").map{(title,tag)->
                    tile(title){voice?.cancel();language=tag;ready="";add.visibility=View.GONE;prompt.text="Speech language · $title"}
                }.toTypedArray())
                val mic=Dictation(ctx,{prompt.text=it}){phrase->
                    if(allowed() && panel===surface){
                        ready=phrase
                        prompt.text=phrase
                        add.visibility=View.VISIBLE
                    }
                }
                voice=mic
                row(tile("Start"){if(allowed()){ready="";add.visibility=View.GONE;mic.start(language)}},
                    tile("Cancel"){close()})
                grid.put(add,48,top=6)
            }
            "GIFs"->{
                val line=ctx.stack(true)
                reactions.forEach{(label,res)->
                    line.put(ImageView(ctx).apply{
                        contentDescription="Insert $label GIF"
                        setImageResource(res)
                        if(motionAllowed)(drawable as? android.graphics.drawable.Animatable)?.start()
                        pad(4)
                        setOnClickListener{if(allowed())sticker(label)}
                    },100,1f)
                }
                grid.put(line,top=8)
                note("Tap to share in an app that accepts GIFs.")
            }
            "Write","Glide"->{
                grid.put(InkPanel(ctx,name=="Glide",::putText))
            }
            "Languages","Translate","Emoji"->grid.put(LocalTools(ctx,name,::putText){if(allowed())edit(it)})
            "Edit text"->{
                var select=false
                fun move(label:String,description:String,key:Int)=tile(label){
                    if(allowed())when(key){
                        KeyEvent.KEYCODE_DPAD_LEFT->move(-1,0,select)
                        KeyEvent.KEYCODE_DPAD_RIGHT->move(1,0,select)
                        KeyEvent.KEYCODE_DPAD_UP->move(0,-1,select)
                        else->move(0,1,select)
                    }
                }.apply{
                    contentDescription=description
                    setAutoSizeTextTypeUniformWithConfiguration(14,24,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                }
                fun command(label:String,id:Int)=tile(label){if(allowed())edit(id)}
                row(move("←","Left",KeyEvent.KEYCODE_DPAD_LEFT),move("↑","Up",KeyEvent.KEYCODE_DPAD_UP),
                    move("↓","Down",KeyEvent.KEYCODE_DPAD_DOWN),move("→","Right",KeyEvent.KEYCODE_DPAD_RIGHT))
                row(command("Select all",android.R.id.selectAll),command("Copy",android.R.id.copy),command("Paste",android.R.id.paste))
                lateinit var selectButton:Button
                selectButton=tile("Select"){
                    select=!select
                    selectButton.text=if(select)"Selecting" else "Select"
                    selectButton.isSelected=select
                }
                row(selectButton,tile("Cut"){if(allowed())edit(android.R.id.cut)})
                grid.put(PrecisionPad(ctx,board.gestureFit){x,y->if(allowed())move(x,y,select)},78,top=6)
            }
            "Appearance"->{
                SilkStyle.values().toList().chunked(3).forEach { group->row(*group.map{palette->
                    tile((if(style==palette)"✓ " else "")+palette.title){
                        ctx.prefs.edit().putInt("silkStyle",palette.ordinal).apply()
                        restyle()
                        show("Appearance")
                    }.apply{
                        background=ctx.round(palette.key,28).apply{setStroke(ctx.dp(2),Color.parseColor(palette.accent))}
                        setTextColor(Color.parseColor(palette.text))
                        isSelected=style==palette
                    }
                }.toTypedArray())}
                val preview=ctx.label("",19,style.text).apply{gravity=Gravity.CENTER}
                fun size(n:Int){
                    val value=n.coerceIn(16,29)
                    ctx.prefs.edit().putInt("legend",value).apply()
                    preview.text="Aa"
                    preview.textSize=(value-2).toFloat()
                    preview.contentDescription="Letter size ${value-2}"
                }
                size(ctx.legend)
                row(tile("A−"){size(ctx.legend-1)}.apply{contentDescription="Smaller letters"},
                    preview,tile("A+"){size(ctx.legend+1)}.apply{contentDescription="Larger letters"})
                fun gap(title:String,n:Int)=tile(title){
                    ctx.prefs.edit().putInt("spacing",n).apply()
                    close()
                }
                row(gap("Tighter",-1),gap("Regular gap",0),gap("Wider gap",1))
                row(tile("Reset letters"){size(21)},tool("Resize",R.drawable.silk_arrows_out_line_vertical_bold))
            }
            "Quick phrases"->{
                if(Shortcuts.items.isEmpty())note("Add your own phrases in SteadyTouch under Privacy & help.")
                else Shortcuts.items.forEach{phrase->row(tile(phrase){if(allowed()){close();insert(phrase)}}.apply{
                    maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
                })}
            }
            "Feedback"->{
                toggle("Vibrate on tap","haptic",true)
                toggle("Key previews","previews",true)
                toggle("Space gestures","cursorGesture",true)
                toggle("Reduce motion","reduce")
                toggle("Vibrate for Undo or Restore","recoveryFeedback")
                toggle("Key sounds","sound")
            }
            "Typing tips"->{
                note("Hold Space, then slide to move the cursor. Edit text also lets you select.")
                note("Hold a vowel or period for more characters. Double-tap Shift for Caps Lock.")
                note("Press Backspace right after a correction to undo it. Tap Restore to bring back a filtered tap.")
                note("Tap the shield to pause typing help. Practice in SteadyTouch anytime.")
            }
        }
        host.addView(surface,FrameLayout.LayoutParams(-1,-1))
        surface.arrive(14,0,.965f,260)
    }
}
