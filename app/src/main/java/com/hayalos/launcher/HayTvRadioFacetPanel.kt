package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HayTvRadioFacetPanel(
    metadata:List<HayTvRadioFacetPolicy.Meta>,
    country:String?,
    tag:String?,
    changeCountry:(String?)->Unit,
    changeTag:(String?)->Unit
){
    val facets=remember(metadata){HayTvRadioFacetPolicy.facets(metadata)}
    @Composable fun strip(values:List<HayTvRadioFacetPolicy.Facet>,selected:String?,change:(String?)->Unit,tagName:String){
        LazyRow(Modifier.fillMaxWidth().testTag(tagName),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            item(key="all"){
                HayTvTextButton(onClick={change(null)},modifier=Modifier.widthIn(min=76.dp)){Text(if(selected==null)"✓ Tümü" else "Tümü",fontSize=11.sp)}
            }
            items(values,key={"facet:"+it.key}){facet->
                HayTvTextButton(onClick={change(facet.key)},modifier=Modifier.widthIn(min=95.dp,max=180.dp)){
                    Text((if(selected==facet.key)"✓ "else "")+facet.label+" • "+facet.count,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
    Text("Ülke • mevcut radyo kataloğu",fontSize=12.sp)
    strip(facets.countries,country,changeCountry,"radio-country-facets")
    Text("Tür / etiket • ${facets.tags.size} seçenek",fontSize=12.sp)
    strip(facets.tags.take(256),tag,changeTag,"radio-genre-facets")
    Text("Bilinmiyor, ülke veya tür bilgisi sağlanmamış istasyonlardır. Filtre yeni kaynak indirmez, çalan radyoyu kesmez.",fontSize=10.sp)
    if(facets.tags.size>256)Text("En yaygın 256 etiket gösteriliyor.",fontSize=10.sp)
    if(country!=null||tag!=null)HayTvTextButton(onClick={changeCountry(null);changeTag(null)},modifier=Modifier.fillMaxWidth()){Text("Radyo filtrelerini temizle")}
}
