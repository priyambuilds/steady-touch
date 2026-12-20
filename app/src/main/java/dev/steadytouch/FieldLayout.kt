package dev.steadytouch

import android.text.InputType.*

internal data class FieldLayout(val pad:List<List<String>> = emptyList(),val quick:String=","){
    companion object{
        val symbols=listOf("1234567890","@#₹_&-+()","!?/:;'\"")
        val more=listOf("~`|$[]÷×*∆","£€₹^°={}\\","%©®™✓<>")
        private val code=Regex("(?i)\\b(otp|pin|verification code|one[ -]?time( code| password)?|2fa|mfa)\\b")
        fun forType(type:Int,hint:String="",pads:Boolean=true):FieldLayout{
            val kind=type and TYPE_MASK_CLASS
            val variant=type and TYPE_MASK_VARIATION
            if(kind==TYPE_CLASS_TEXT){
                when(variant){
                    TYPE_TEXT_VARIATION_EMAIL_ADDRESS,TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> return FieldLayout(quick="@")
                    TYPE_TEXT_VARIATION_URI -> return FieldLayout(quick="/")
                }
                if(variant!=TYPE_TEXT_VARIATION_NORMAL || !code.containsMatchIn(hint))return FieldLayout()
            }else if(kind !in listOf(TYPE_CLASS_NUMBER,TYPE_CLASS_PHONE,TYPE_CLASS_DATETIME))return FieldLayout()
            if(!pads)return FieldLayout()
            val side=when(kind){
                TYPE_CLASS_PHONE -> listOf("+","*","#","space")
                TYPE_CLASS_DATETIME -> listOf("/",":","-",".")
                TYPE_CLASS_NUMBER -> listOf(if(type and TYPE_NUMBER_FLAG_SIGNED!=0)"-" else "",
                    if(type and TYPE_NUMBER_FLAG_SIGNED!=0)"+" else "",
                    if(type and TYPE_NUMBER_FLAG_DECIMAL!=0)"." else "",
                    if(type and TYPE_NUMBER_FLAG_DECIMAL!=0)"," else "")
                else -> listOf("ABC","","","")
            }
            val matrix=listOf(listOf("1","2","3"),listOf("4","5","6"),listOf("7","8","9"),listOf("⌫","0","↵"))
            return FieldLayout(matrix.mapIndexed{i,row->if(side.all{it.isEmpty()})row else row+side[i]})
        }
    }
}
