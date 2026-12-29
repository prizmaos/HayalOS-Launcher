package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Exact packaged extra guide is opt-in; no arbitrary fallback or broadcaster authorization claim. */
@Composable internal fun HayTvEpgFallbackConsentRow(enabled:Boolean,feedback:String,onChange:(Boolean)->Unit){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text("İsteğe bağlı ek topluluk rehberi",fontSize=12.sp)
        Text(HayTvEpgFallbackConsent.URL,fontSize=10.sp,maxLines=3)
        Text("Yalnız bu paketli kaynakta eksik programları tamamlamak için kullanılır. Kişisel kullanım iznini doğrulayın; yayın yetkisi belgesi değildir. Varsayılan kapalıdır.",fontSize=10.sp)
        HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={onChange(!enabled)}){
            Text(if(enabled)"✓ İzin açık · ek rehberi kapat"else "Bu ek rehbere izin ver")
        }
        if(feedback.isNotBlank())Text(feedback,fontSize=10.sp)
    }
}
