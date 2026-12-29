package com.hayalos.launcher

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

/** No additional search/network source: try at most the two known, distinct artwork models. */
internal object MediaDetailArtworkPolicy {
    fun models(primary:String,alternate:String):List<String> =
        listOf(primary,alternate).filter { it.isNotBlank() }.distinct()

    fun afterFailure(models:List<String>,index:Int,failedModel:String):Int =
        if(index in models.indices && models[index]==failedModel) index+1 else index
}

/** A failed image gets one known alternative, then the same native icon as missing artwork. */
@Composable
internal fun DetailArtworkImage(
    contentId:String,primary:String,alternate:String,title:String,scale:ContentScale,
    fallback:@Composable ()->Unit
){
    val models=remember(primary,alternate){MediaDetailArtworkPolicy.models(primary,alternate)}
    var index by remember(contentId,models){mutableIntStateOf(0)}
    val model=models.getOrNull(index)
    if(model==null)fallback()
    else key(contentId,model){
        if(scale==ContentScale.Crop){
            val accent=LocalTheme.current.hues.a
            MediaPosterLayerSurface(mediaPosterLayers(),accent){modifier->
                AsyncImage(model=model,contentDescription=title,modifier=modifier,contentScale=scale,
                    onError={index=MediaDetailArtworkPolicy.afterFailure(models,index,model)})
            }
        }else AsyncImage(model=model,contentDescription=title,modifier=Modifier.fillMaxSize(),contentScale=scale,
            onError={index=MediaDetailArtworkPolicy.afterFailure(models,index,model)})
    }
}
