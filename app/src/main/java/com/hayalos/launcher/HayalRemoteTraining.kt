package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Practice focus navigation and OK without starting a real app or executing a remote command. */
@Composable
internal fun HayalRemoteTrainingCard(){
    var active by remember{mutableStateOf(false)}
    var state by remember{mutableStateOf(HayalRemoteTrainingPolicy.State())}
    var feedback by remember{mutableStateOf("")}
    InformationCard("Kumanda alıştırması",Modifier.fillMaxWidth().testTag("hayal-guide-training")){
        if(!active){
            InfoText("Yön tuşlarıyla hedefe gitmeyi ve OK ile seçmeyi dene. Hiçbir gerçek uygulama açılmaz.")
            InfoActionButton("Alıştırmayı başlat",Modifier.fillMaxWidth()){
                state=HayalRemoteTrainingPolicy.State();feedback="";active=true
            }
        }else if(state.complete){
            InfoText("Alıştırma tamamlandı: ${HayalRemoteTrainingPolicy.total} / ${HayalRemoteTrainingPolicy.total} hedef. Hatalı seçim: ${state.mistakes}.")
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                InfoActionButton("Tekrar dene",Modifier.weight(1f)){state=HayalRemoteTrainingPolicy.State();feedback=""}
                InfoActionButton("Bitir",Modifier.weight(1f)){active=false}
            }
        }else{
            val target=HayalRemoteTrainingPolicy.target(state)
            InfoText("Hedef ${state.step+1} / ${HayalRemoteTrainingPolicy.total}: ${target?.label.orEmpty()}")
            InfoText("Yön tuşlarıyla hedefe odaklan, OK'a bas. Dokunmatik kullanım da çalışır.",muted=true)
            HayalRemoteTrainingPolicy.tiles.chunked(3).forEach{row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    row.forEach{tile->
                        InfoActionButton(tile.label,Modifier.weight(1f).testTag("training-${tile.id}"),selected=tile.id==target?.id){
                            val prior=state
                            state=HayalRemoteTrainingPolicy.press(prior,tile.id)
                            feedback=if(state.step>prior.step)"Doğru! Sıradaki hedefe geç." else "Bu bir deneme. Belirtilen hedefi seç."
                        }
                    }
                }
            }
            if(feedback.isNotBlank())InfoText(feedback)
            InfoActionButton("Alıştırmayı kapat",Modifier.fillMaxWidth()){active=false}
        }
    }
}
