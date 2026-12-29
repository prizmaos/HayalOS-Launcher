package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Navigation is scoped to the preview. Parent is responsible for any explicit resume. */
@Composable internal fun HayBookPreviewNavigator(page:Int,total:Int,active:Boolean,onNavigate:(Int)->Unit,onResume:()->Unit){
    val palette=LocalHayBookPalette.current
    var draft by remember(page,total){mutableStateOf((page+1).toString())}
    var notice by remember(page,total){mutableStateOf("")}
    if(!HayBookReaderNavigationPolicy.valid(page,total))return
    Text("Önizleme • Sayfa ${page+1}/$total",color=palette.accent,fontWeight=FontWeight.Bold)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        listOf(-10,-1,1,10).forEach{step->
            val target=HayBookReaderNavigationPolicy.step(page,total,step)
            if(target!=null)BookKey(if(step>0)"+$step" else "$step",if(step<0)Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,Modifier.weight(1f),contentId="book_preview_step_$step"){if(active)onNavigate(target)}
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        HayalGatedTextField(draft,{draft=it.filter{c->c in '0'..'9'}.take(6)},singleLine=true,modifier=Modifier.weight(1.4f),label={Text("Önizleme sayfası")})
        BookKey("Sayfayı seç",Icons.Rounded.ArrowForward,Modifier.weight(1f),contentId="book_preview_go"){
            if(active){
                val target=HayBookReaderNavigationPolicy.oneBased(draft,total)
                if(target!=null){notice="";onNavigate(target)}else notice="1–$total arasında geçerli bir sayfa yazın."
            }
        }
    }
    if(notice.isNotBlank())Text(notice,color=palette.muted,fontSize=11.sp)
    Text("Önizleme okuma konumunu değiştirmez.",color=palette.muted,fontSize=11.sp)
    BookKey("Bu sayfadan okumaya dön",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),contentId="book_preview_resume"){if(active)onResume()}
}
