# Yerel lisanslı tema ikonları ve yazı tipleri

Gerçek Android dosya seçici yalnız kullanıcının seçtiği TTF/OTF veya PNG belgesini okur. Ağdan içerik, uygulama, ZIP, SVG/XML, uzaktan font, HTML ve kod paketi alınmaz. MIME, dosya başlığı, boyut ve tablo/PNG yapısı denetlenir. PNG 16–512 piksel, 8 bit, 1 MiB; Android bitmap olarak çözer ve metadata/ek içeriği taşımadan yeniden PNG kodlar. Font en çok 4 MiB statik tek yüzlü SFNT TrueType/OpenType; tablo sınırları, çakışma, temel cmap/name/head/maxp/hmtx/loca ve kısıtlı embedding bayrağı denetlenir; Android Typeface gerçekten dosyayı yükler. SVG/bitmap/Graphite/variable font tabloları, koleksiyonlar, webfont ve arşivler reddedilir; font dosya verileri uygulama kodu olarak çalıştırılmaz.

Yalnız Ana profil seçili temada dosya ekler/kaldırır. Eser adı, üretici, lisans/izin kaynağı ve kullanıcının izin beyanı gerekli. Kendi eseri/yerel izin, CC0, CC-BY, OFL (font), Apache seçenekleri vardır; lisans bağımsız olarak doğrulanmış kabul edilmez. Dosya ve provenance özel noBackup dizininde, orijinal yol/URI saklanmadan SHA-256 kimliğiyle tutulur. 48 kayıt, 24 MiB toplam sınır; dosya verisi ve indeks yazımı doğrulanır, önceden var olan veya başka tema varlıkları körlemesine silinmez. Yerel tema varlıkları mevcut sayısal .hayaltheme paylaşımına, bulut yedeğine veya internet kataloğuna eklenmez. Çocuk/misafir varsayılan yerleşik varlıkları kullanır. Kaynak belgesi silinmez; kaldırma yalnız yerel tema atamasını kaldırır.

## Gerçek görüntüleme

Tema ayarları → Kişisel tema görünümlerim → Yerel lisanslı ikon ve yazı tipi. Dosyanın gerçek font/PNG önizlemesi gösterilir; ayrıca “Bu temaya uygula” onayı verilmeden kalıcı atama yapılmaz. Font, ortak `themeElementFontFamily` varsayılan ailesi ve doğrudan `ApprovedHtmlHome.kt / HtmlThemeNavigation` gezinme etiketlerinde gerçek Android Typeface/Compose FontFamily olarak kullanılır; diğer açık seçili sistem yazı ailesi ayarları korunur. HTML gezinmesinin üç yerleşim dalında gerçek içe aktarılan PNG gösterilir; focus/action ve varsayılan çizim geri dönüşü korunur. Güvenlik, arama ve ayarlar ikonları değiştirilmez.

Diğer gerçek TvHome çizim yolları için aşağıdaki **ayrı bağlama hunki** üst ajanın mevcut Home değişiklikleriyle birleştirilir. Bu dosyada TvHome toplu blob değişmedi; diğer renderer'lar bu bağlanmadan tamamlandı sayılmaz.

- `SignatureHomeHeader`, `val itemContent:@Composable ()->Unit` içindeki mevcut `if (appearance.customGlyph.isNotBlank()) ... else StyledTopIcon(...)` ifadelerinin tümünü şu şekilde sar:
```kotlin
HayalImportedNavigationIcon(theme.id,key,iconModifier,label) {
    // Mevcut customGlyph veya StyledTopIcon dalı aynen burada.
}
```
  Ardından aynı item label Text çağrısına `fontFamily=HayalImportedThemeFont(theme.id) ?: androidx.compose.ui.text.font.FontFamily.Default` ekle.
- `NovaCommandNavigation` — `val iconSize = 19.dp * TopIconAppearancePrefs.scale(context, appearanceKey)` satırından hemen sonraki customGlyph ve StyledTopIcon dallarını:
```kotlin
HayalImportedNavigationIcon(theme.id,key,Modifier.size(iconSize).rotate(appearance.rotation.toFloat()).then(
    if (appearance.ring) Modifier.border(1.dp,tint,androidx.compose.foundation.shape.CircleShape) else Modifier
),label) {
    // Mevcut customGlyph veya StyledTopIcon dalı aynen burada.
}
```
  Aynı `appearance.customLabel.ifBlank { label }` Text çağrısına yerel fontu veya varsayılanı ver.
- `ScenicHomeNavigation` içindeki `StyledTopIcon(icon = item.icon, contentDescription = item.label,...)` çağrısını:
```kotlin
HayalImportedNavigationIcon(theme.id,item.key,Modifier.size((if(compact)15.dp else 19.dp)*TopIconAppearancePrefs.scale(context,prefKey))
    .rotate(appearance.rotation.toFloat()),item.label) {
    // Mevcut StyledTopIcon çağrısı aynen burada.
}
```
  Etikette yerel font veya eski varsayılan kullan.
- `ArtReferenceSidebar`: `val brand = when(entry.route)...` hemen ardından üç mevcut brand/ReferenceArtNavIcon/Icon dalını:
```kotlin
HayalImportedNavigationIcon(theme.id,entry.route,Modifier.size(if(gold)27.dp else 28.dp),entry.label) {
    // Mevcut brand, ReferenceArtNavIcon, Icon dalları aynen burada.
}
```
  Altın tema etiketi `fontFamily=HayalImportedThemeFont(theme.id) ?: artTitleFont(theme)`; etiketsiz eski sanat temasına yeni etiket ekleme.
- Klasik nav (`val iconKey = when(label.lowercase(Locale.ROOT))` ve `iconAppearance.customGlyph.isNotBlank()`): mevcut Text/brand/StyledTopIcon dallarını:
```kotlin
HayalImportedNavigationIcon(LocalTheme.current.id,iconKey,
    Modifier.size((if(ultraCompact)17.dp else if(compact)20.dp else 23.dp)*iconScale)
        .rotate(iconAppearance.rotation.toFloat()),label) {
    // Mevcut ikon dalları; suStyle süsü sarmalayıcı dışında kalır.
}
```
  Aynı etiketin `fontFamily = when (elementAppearance.font)` ifadesinde 0 seçeneği `HayalImportedThemeFont(LocalTheme.current.id) ?: androidx.compose.ui.text.font.FontFamily.SansSerif`; 1–4 önceki sistem seçimlerini korur. Erişilebilir etiket, focus, click, long-click, görünürlük ve gerçek sayfa rotaları değişmez.

Üç JVM test grubu yalnız veri biçimi/izin/sınır denetimleri için yazıldı; SFNT örneği yapısal test fikstürüdür, gerçek kullanılabilir font olarak sunulmaz. Fiziksel TV'de gerçek kullanıcının izinli TTF/OTF ve PNG ile seçme, önizleme, uygulama, tema değişimi, çocuk/misafir, bozuk dosya, silme, yeniden başlatma ve font fallback kabulü gereklidir. Bu değişiklikte ağdan telifli varlık alınmadı, bağımsız lisans iddiası, APK derlemesi veya CI yapılmadı.

Android/Compose API başvurusu: https://developer.android.com/reference/kotlin/androidx/compose/ui/text/font/package-summary
