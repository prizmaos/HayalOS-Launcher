package com.hayalos.launcher

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun SceneAtmosphereDialog(onDismiss:()->Unit){
    val context=LocalContext.current
    val theme=LocalTheme.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    val original=remember(theme.id,SceneAtmospherePrefs.revision){SceneAtmospherePrefs.read(context,theme.id)}
    var draft by remember(theme.id,original){mutableStateOf(original?:SceneAtmospherePolicy.Settings())}
    fun <T> next(items:List<T>,current:T)=items[(items.indexOf(current)+1).coerceAtLeast(0)%items.size]
    fun hour(h:Int)="%02d:00".format(java.util.Locale.ROOT,h)
    HayalDialogFocusGuard("scene_atmosphere")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Canlı atmosfer ve gece sahnesi")},text={
        Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Yalnız arka plan. Hareket kapalıysa veya hafif moddaysa sabit görünüm kullanılır. Gece karartması cihaz parlaklığına, tam ekran videoya ve kitap sayfasına dokunmaz.")
            if(original==null)Text("Ayar okunamadı; mevcut seçim korunacak.")
            else {
                Box(Modifier.fillMaxWidth().aspectRatio(16f/9).background(homeBackgroundBrush(theme))){
                    AtmosphereCanvas(draft.effect,draft.intensity,false,Modifier.fillMaxSize())
                    if(draft.nightEnabled)Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=(draft.shade/100f).let{if(theme.light)it.coerceAtMost(.12f)else it})))
                }
                Text("Sabit önizleme • gece açıksa en yüksek gölge")
                TextButton(onClick={draft=draft.copy(effect=next(SceneAtmospherePolicy.Effect.entries.toList(),draft.effect))}){Text("Ana sayfa efekti: ${draft.effect.label}")}
                TextButton(onClick={draft=draft.copy(intensity=next(SceneAtmospherePolicy.intensities,draft.intensity))}){Text("Efekt yoğunluğu: %${draft.intensity}")}
                TextButton(onClick={draft=draft.copy(nightEnabled=!draft.nightEnabled)}){Text(if(draft.nightEnabled)"Otomatik gece: AÇIK" else "Otomatik gece: KAPALI")}
                if(draft.nightEnabled){
                    Text("Gece başlangıcı: ${hour(draft.startHour)}")
                    Row{
                        TextButton(onClick={draft=draft.copy(startHour=(draft.startHour+23)%24)}){Text("−1 saat")}
                        TextButton(onClick={draft=draft.copy(startHour=(draft.startHour+1)%24)}){Text("+1 saat")}
                    }
                    Text("Gece bitişi: ${hour(draft.endHour)}")
                    Row{
                        TextButton(onClick={draft=draft.copy(endHour=(draft.endHour+23)%24)}){Text("−1 saat")}
                        TextButton(onClick={draft=draft.copy(endHour=(draft.endHour+1)%24)}){Text("+1 saat")}
                    }
                    TextButton(onClick={draft=draft.copy(shade=next(SceneAtmospherePolicy.shades,draft.shade))}){Text("Gece gölgesi: %${draft.shade}")}
                    Text("İlk ve son 30 dakikada yumuşak geçiş. Açık temada okunabilirlik için en fazla %12 gölge.")
                }
                if(!draft.valid())Text("Başlangıç ve bitiş farklı olmalı.")
            }
        }
    },confirmButton={TextButton(enabled=original!=null&&draft.valid()&&draft!=original,onClick={
        val saved=original?.let{SceneAtmospherePrefs.save(context,theme.id,it,draft)}==true
        Toast.makeText(context,if(saved)"Atmosfer kaydedildi." else "Ayar kaydedilemedi.",Toast.LENGTH_SHORT).show()
    }){Text("Kaydet")}},dismissButton={TextButton(onClick=onDismiss){Text("Kapat")}})
}
