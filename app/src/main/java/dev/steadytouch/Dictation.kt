package dev.steadytouch

import android.content.*
import android.os.*
import android.speech.*

/** No fallback to a network recognizer. Owned by a single visible keyboard panel. */
internal class Dictation(private val ctx:Context, private val status:(String)->Unit, private val result:(String)->Unit){
    private var recognizer:SpeechRecognizer?=null
    fun cancel(){
        val old=recognizer
        recognizer=null
        old?.cancel()
        old?.destroy()
    }
    fun start(language:String=""){
        cancel()
        if(Build.VERSION.SDK_INT<31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)){
            status("On-device speech recognition isn’t available here.")
            return
        }
        if(ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            status("To enable the microphone, open SteadyTouch → Privacy & help → Offline voice typing.")
            return
        }
        runCatching{
            val current=SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
            recognizer=current
            current.setRecognitionListener(object:RecognitionListener{
                override fun onReadyForSpeech(params:Bundle?) { if(current===recognizer)status("Listening…") }
                override fun onBeginningOfSpeech(){}
                override fun onEndOfSpeech(){ if(current===recognizer)status("Finishing…") }
                override fun onRmsChanged(v:Float){}
                override fun onBufferReceived(buffer:ByteArray?){}
                override fun onEvent(type:Int,params:Bundle?){}
                override fun onPartialResults(partial:Bundle?){}
                override fun onError(error:Int){
                    if(current!==recognizer)return
                    cancel()
                    status("No offline result. Check your speech language pack or try again.")
                }
                override fun onResults(results:Bundle){
                    if(current!==recognizer)return
                    val phrase=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    cancel()
                    if(!phrase.isNullOrBlank())result(phrase) else status("No speech detected.")
                }
            })
            status("Starting microphone…")
            current.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .apply{if(language.isNotEmpty())putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)}
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))
        }.onFailure{
            cancel()
            status("Voice typing unavailable.")
        }
    }
}
