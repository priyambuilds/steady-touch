package dev.steadytouch

import android.content.Context
import android.graphics.Color
import android.view.*
import android.widget.*

/** Keys in the search panels never write the query to the editor. */
internal class LocalTools(ctx:Context,private val mode:String,private val insert:(String)->Unit,
                         private val edit:(Int)->Unit):LinearLayout(ctx){
    private val palette=ctx.silk
    private val area=ctx.stack()
    private val filters=ctx.stack()
    private var query=""
    private val emoji=linkedMapOf(
        "Faces" to "😀grin 😄happy 😂laugh 😊smile 🥰love 😅sweat 😍heart 😎cool 🙃upside 🙂smile 🥲tear 🤔think 😢cry 😴sleep 😘kiss 😋yum 🤣laugh 😇angel 🥳party 😕confused 😔sad 😤mad 😡angry 😭cry",
        "Hands" to "👍yes 👋wave 🙏thanks 👏clap 🤝shake 🤗hug 🙌raise 👌ok ✌️peace 🤞luck 🤟love 💪strong 👀eyes 💯hundred 🔥fire ✅check",
        "Love" to "❤️heart 💛yellow 💙blue 🩷pink 💜purple 🧡orange 💚green 🖤black 🤍white 💕hearts 💖sparkle 💘arrow",
        "Nature" to "☀️sun ⭐star 🌈rainbow 🌙moon ⛅cloud 🌊wave 🌻flower 🍀luck 🌍earth ✨sparkles 🐱cat 🐶dog 🐰rabbit 🐼panda 🐦bird 🐝bee 🦋butterfly 🐢turtle 🐘elephant",
        "Food" to "🍉melon 🍒cherry 🍕pizza 🎂cake 🍫chocolate 🍿popcorn 🍔burger 🍪cookie 🍎apple ☕coffee 🍇grapes 🥭mango",
        "More" to "🎉party ⚽football 🏏cricket 🏆win 🎁gift 🎶music 🚀rocket 💡idea 📍pin 🏠home 🚗car 🌸flower")
    private val phrases=listOf(
        "hello|नमस्ते|hola","how are you|आप कैसे हैं|cómo estás","thank you|धन्यवाद|gracias",
        "please|कृपया|por favor","yes|हाँ|sí","no|नहीं|no","help me|मेरी मदद करें|ayúdame",
        "good morning|सुप्रभात|buenos días","good night|शुभ रात्रि|buenas noches",
        "see you soon|जल्द मिलते हैं|hasta pronto","call me|मुझे फ़ोन करें|llámame",
        "i am here|मैं यहाँ हूँ|estoy aquí","i need water|मुझे पानी चाहिए|necesito agua",
        "where are you|आप कहाँ हैं|dónde estás","sorry|माफ़ कीजिए|perdón","goodbye|अलविदा|adiós"
    ).map{it.split('|')}
    private fun key(s:String,large:Boolean=false,act:()->Unit)=ctxButton(context,s,large,act)
    private fun ctxButton(c:Context,s:String,large:Boolean,act:()->Unit)=c.action(s,false,act).apply{
        pad(1,0);minWidth=0;minimumWidth=0
        setTextColor(Color.parseColor(palette.text))
        background=c.round(palette.key,12)
        setAutoSizeTextTypeUniformWithConfiguration(10,if(large)22 else 15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        maxLines=1
    }
    private fun line(parent:LinearLayout,cells:List<View>,height:Int=46){
        val r=context.stack(true)
        cells.forEachIndexed{i,v->
            if(i>0)r.addView(Space(context),context.dp(4),1)
            r.put(v,height,1f)
        }
        parent.put(r,top=4)
    }
    private fun keys(parent:LinearLayout,text:String,act:(String)->Unit){
        line(parent,text.map{ch->key(ch.toString(),true){act(ch.toString())}})
    }
    private fun languages(which:Int){
        area.removeAllViews()
        val layouts=listOf(rows,listOf("qwertyuiop","asdfghjklñ","zxcvbnmáé","íóúü¿¡.,"),
            listOf("अआइईउऊएऐओऔ","कखगघङचछजझञ","टठडढणतथदधन","पफबभमयरलव","शषसहक्ष़।","ािीुूृेैोौ","ंँ्ःऋड़","०१२३४५६७८९"),
            listOf("অআইঈউঊঋএঐওঔ","কখগঘঙচছজঝঞ","টঠডঢণতথদধন","পফবভমযরলশষ","সহড়ঢ়য়ৎ।","ািীুূৃেৈোৌ","ংঃঁ়্","০১২৩৪৫৬৭৮৯"))
        layouts[which].forEach{keys(area,it,insert)}
        line(area,listOf(key("Space"){insert(" ")},key("⌫",true){edit(KeyEvent.KEYCODE_DEL)}))
    }
    private fun showEmoji(group:String=""){
        area.removeAllViews()
        val matches=emoji.filterKeys{group.isEmpty() || it==group}.flatMap{(category,items)->
            items.split(' ').mapNotNull{entry->
                val name=entry.dropWhile{it !in 'a'..'z'}
                if(query in name || query in category.lowercase()) entry.removeSuffix(name) to name else null
            }
        }
        if(matches.isEmpty())area.put(context.label("No matches",15,palette.muted))
        matches.chunked(7).forEach{chunk->
            line(area,chunk.map{(symbol,name)->key(symbol,true){insert(symbol)}.apply{contentDescription=name}})
        }
    }
    private fun search(){
        filters.removeAllViews()
        val display=context.label("Search emoji",16,palette.text).apply{gravity=Gravity.CENTER;isSaveEnabled=false}
        fun update(){
            display.text=query.ifEmpty{"Search emoji"}
            showEmoji()
        }
        line(filters,listOf(key("Categories"){query="";categories()},display,key("⌫"){query=query.dropLast(1);update()}))
        rows.forEach{keys(filters,it){c->if(query.length<20)query+=c;update()}}
        update()
    }
    private fun categories(){
        filters.removeAllViews()
        val header=context.stack(true)
        (listOf("Search","All")+emoji.keys).forEach{label->
            header.addView(key(label){if(label=="Search")search()else showEmoji(if(label=="All")"" else label)},
                context.dp(76),context.dp(45))
        }
        filters.put(HorizontalScrollView(context).apply{addView(header)})
        showEmoji()
    }
    private fun translate(target:Int){
        area.removeAllViews()
        area.put(context.label("Offline phrasebook · tap to insert the translation",14,palette.muted))
        phrases.forEach{phrase->
            area.put(key(phrase[0]+"   →   "+phrase[target]){insert(phrase[target])},48,top=5)
        }
    }
    init{
        orientation=VERTICAL
        put(filters);put(area)
        when(mode){
            "Emoji"->categories()
            "Translate"->{
                line(filters,listOf(key("Hindi"){translate(1)},key("Spanish"){translate(2)}))
                translate(1)
            }
            else->{
                line(filters,listOf("English","Español","हिन्दी","বাংলা").mapIndexed{i,name->key(name){languages(i)}})
                languages(2)
            }
        }
    }
}

internal class PrecisionPad(ctx:Context,private val fit:GestureFit,private val emit:(Int,Int)->Unit):TextView(ctx){
    private var track:TrackMotion?=null
    init{
        text="Slide here to move precisely"
        gravity=Gravity.CENTER
        background=ctx.round(ctx.silk.key,18)
        setTextColor(Color.parseColor(ctx.silk.text))
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        val x=event.x/resources.displayMetrics.density
        val y=event.y/resources.displayMetrics.density
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{parent.requestDisallowInterceptTouchEvent(true);track=TrackMotion(x,y,fit)}
            MotionEvent.ACTION_MOVE->track?.move(x,y,emit)
            else->track=null
        }
        return true
    }
}
