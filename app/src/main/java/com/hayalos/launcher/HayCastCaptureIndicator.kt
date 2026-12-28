package com.hayalos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Independent of the quiet notification setting; immediate local stop remains accessible. */
@Composable internal fun HayCastCaptureIndicator(modifier:Modifier=Modifier){
    val context=LocalContext.current
    var recording by remember{mutableStateOf(HayCastCaptureService.isRecording(context))}
    var sharing by remember{mutableStateOf(HayCastWebRtcCaptureService.isStreaming(context))}
    val actions=HayCastCaptureIndicatorPolicy.actions(recording,sharing)
    LaunchedEffect(context){
        while(true){
            recording=HayCastCaptureService.isRecording(context)
            sharing=HayCastWebRtcCaptureService.isStreaming(context)
            delay(if(recording||sharing)400L else 1000L)
        }
    }
    if(actions.isEmpty())return
    Column(modifier.background(Color(0xF2231518),RoundedCornerShape(10.dp))
        .border(1.dp,Color(0xFFEF8B88),RoundedCornerShape(10.dp)).padding(5.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
        actions.forEach{action->
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                Text("● "+action.title,color=Color(0xFFFFB0AC),fontSize=11.sp)
                FocusBox(Modifier.heightIn(min=28.dp).widthIn(min=72.dp),RoundedCornerShape(6.dp),focusSection="haycast_capture_indicator",contentId=action.name,onClick={
                    when(action){
                        HayCastCaptureIndicatorPolicy.Action.RECORDING->if(HayCastCaptureService.isRecording(context))runCatching{HayCastCaptureService.stop(context)}
                        HayCastCaptureIndicatorPolicy.Action.SHARING->if(HayCastWebRtcCaptureService.isStreaming(context))runCatching{HayCastWebRtcCaptureService.stop(context)}
                    }
                }){Text("Durdur",color=Color.White,fontSize=10.sp)}
            }
        }
    }
}
