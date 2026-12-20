package dev.steadytouch

import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.FileNotFoundException

internal val reactions=mapOf("happy" to R.raw.reaction_happy,"love" to R.raw.reaction_love,"wow" to R.raw.reaction_wow)

/** Only these bundled animations can be opened. No filesystem path comes from the request. */
class Reactions:ContentProvider(){
    override fun onCreate()=true
    override fun getType(uri:Uri)=if(uri.lastPathSegment in reactions)"image/gif" else null
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
        val id=reactions[uri.lastPathSegment] ?: throw FileNotFoundException()
        if(mode!="r")throw FileNotFoundException()
        return openPipeHelper(uri,"image/gif",null,id){fd,_,_,_,_->
            runCatching { ParcelFileDescriptor.AutoCloseOutputStream(fd).use{out->
                context!!.resources.openRawResource(id).use{it.copyTo(out)}
            }}
        }
    }
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):MatrixCursor?{
        val id=reactions[uri.lastPathSegment] ?: return null
        val columns=projection ?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
        return MatrixCursor(columns).apply{
            val row=newRow()
            columns.forEach{col->row.add(when(col){
                OpenableColumns.DISPLAY_NAME -> "${uri.lastPathSegment}.gif"
                OpenableColumns.SIZE -> context!!.resources.openRawResource(id).use{it.available()}
                else -> null
            })}
        }
    }
    override fun insert(uri:Uri,values:ContentValues?):Uri?=null
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
}
