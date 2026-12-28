package com.hayalos.launcher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A stable focus surface with a bounded, motion-optional four-icon folder preview. */
@Composable internal fun AppGroupPreviewCard(name:String,members:List<TvApp>,folder:Boolean,compact:Boolean,focused:Boolean,motion:Boolean){
    val theme=LocalTheme.current
    val ctx=LocalContext.current
    val reduced=remember(ctx,motion){shouldReduceSetupMotion(ctx)}
    val scale=if(motion&&!reduced){
        val animated by animateFloatAsState(if(focused)1.06f else 1f,tween(150),label="folder_preview_focus")
        animated
    }else 1f
    val icons=members.take(4)
    val cell=if(compact)19.dp else 24.dp
    val previewSize=cell*2+6.dp
    Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.size(previewSize).graphicsLayer{scaleX=scale;scaleY=scale}
            .clip(RoundedCornerShape(8.dp)).background(homeMuted(theme).copy(alpha=.11f)),contentAlignment=Alignment.Center){
            if(icons.isEmpty())Icon(Icons.Rounded.Apps,null,tint=homeMuted(theme),modifier=Modifier.size(cell))
            else Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                repeat(2){line->
                    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){
                        repeat(2){column->
                            val member=icons.getOrNull(line*2+column)
                            if(member!=null)Image(member.icon,null,Modifier.size(cell).clip(RoundedCornerShape(5.dp)))
                            else Spacer(Modifier.size(cell))
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(if(folder)"KLASÖR" else "GRUP",color=homeMuted(theme),fontSize=8.sp,maxLines=1)
            Text(name,color=homeInk(theme),fontSize=if(compact)11.sp else 13.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text("${members.size} uygulama",color=homeMuted(theme),fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}
