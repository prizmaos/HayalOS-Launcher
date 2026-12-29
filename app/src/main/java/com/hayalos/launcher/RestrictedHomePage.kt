package com.hayalos.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Separate profile home: never renders owner's shelves, history, custom labels, notifications or wallpaper. */
@Composable
internal fun RestrictedHomePage(ui:UiCtx,all:List<TvApp>){
    val ctx=LocalContext.current
    val advanced=AdvancedPrefs.get(ctx)
    val profile=advanced.profile
    val theme=LocalTheme.current
    RestrictedProfileLayoutPrefs.revision
    val layout=RestrictedProfileLayoutPrefs.layout(ctx,theme.id,profile)
    fun allowed(app:TvApp)=advanced.profile==profile&&!advanced.guestExpired()&&!ui.store.hidden.contains(app.pkg)&&advanced.canLaunch(app.pkg)
    val apps=all.filter(::allowed).distinctBy{it.pkg}.sortedBy{it.originalLabel.lowercase(java.util.Locale.forLanguageTag("tr"))}.take(layout.limit)
    Column(Modifier.fillMaxSize().padding(horizontal=26.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(profile.title+" • HayalOS",color=homeInk(theme),fontWeight=FontWeight.Bold,fontSize=24.sp)
        Text("Kişisel ana ekran • yalnız izin verilen uygulamalar",color=homeMuted(theme),fontSize=14.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            GlassButton("Tüm uygulamalar",Icons.Rounded.Apps,Modifier.weight(1f)){ui.go("apps")}
            if(profile==HayalProfile.CHILD&&HayBookChildMode.restricted(ctx)&&HayalSections.pageEnabled(ctx,"haybook"))
                GlassButton("İzinli kitaplar",Icons.Rounded.AutoStories,Modifier.weight(1f)){ui.go("haybook")}
            GlassButton("Profil / Ana kullanıcı",Icons.Rounded.Settings,Modifier.weight(1f)){ui.go("settings")}
        }
        if(apps.isEmpty())Text("Şu anda açılabilir uygulama yok.",color=homeMuted(theme))
        LazyVerticalGrid(GridCells.Adaptive(layout.tileWidth.dp),Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(layout.gap.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            items(apps,key={it.pkg}){app->
                val shape=RoundedCornerShape(14.dp)
                FocusBox(Modifier.fillMaxWidth().height(layout.tileHeight.dp),shape,onClick={if(allowed(app))ui.open(app)}){focused->
                    Column(Modifier.fillMaxSize().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Image(app.icon,null,Modifier.size(layout.iconSize.dp))
                        Text(app.originalLabel,color=homeInk(theme),fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
