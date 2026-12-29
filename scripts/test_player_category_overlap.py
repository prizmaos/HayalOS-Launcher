import unittest
from pathlib import Path
class PlayerCategoryBug(unittest.TestCase):
    def test_provider_composite_groups_are_not_added_as_duplicate_categories(self):
        s=Path('app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        self.assertIn('HayTvLiveCategoryPolicy.catalogKeys(entry.group)',s)
        self.assertNotIn('keys.addAll(matched)\n                if (matched.isEmpty()) keys.add("Diğer")\n                keys.add(entry.group.trim())',s)
    def test_prism_side_mode_panel_reserves_actual_category_rail_and_footer(self):
        s=Path('app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        # Use conservative fallback until actual bottom stack is measured.
        self.assertIn('HayTvPrismGeometry.bottomReserve(playerMaxHeight.value,contentKind in setOf(HayTvAdaptiveKind.FILM,HayTvAdaptiveKind.SERIES)).dp',s)
        self.assertIn('Modifier.onSizeChanged{if(adaptiveFooterHeightPx!=it.height)adaptiveFooterHeightPx=it.height}',s)
        self.assertIn('val adaptiveDockBottomReserve=(if(adaptiveFooterHeightPx>0)with(density){adaptiveFooterHeightPx.toDp()}else fallbackFooterStack)+panelGap',s)
        self.assertIn('contextWide -> adaptiveDockBottomReserve',s)
        self.assertIn('playerMaxHeight - cinemaPanelTop - cinemaPanelBottom',s)
        self.assertIn('val prismModeHeight = cinemaPanelHeight',s)
        self.assertIn('ReferenceInlineCategories(visibleCategoryItems,category,if(contextWide && contextLayout==HayTvAdaptiveLayout.PRISM) "prism"',s)
        geometry=Path('app/src/main/java/com/hayalos/launcher/HayTvLiveCategoryPolicy.kt').read_text()
        self.assertIn('railHeight(viewHeight)+CATEGORY_HEIGHT+footerHeight(movieOrSeries,viewHeight)+34f',geometry)
        self.assertIn('heightIn(max = prismModeHeight)',s)
        self.assertIn('HayTvPrismGeometry.CATEGORY_HEIGHT.dp',s)
    def test_real_channel_logo_is_inset_in_prism_poster(self):
        s=Path('app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        self.assertIn('Modifier.fillMaxWidth(.82f*cardStyle.logoScale).fillMaxHeight(.68f*cardStyle.logoScale).align(Alignment.TopCenter).padding(3.dp)',s)
        policy=Path('app/src/main/java/com/hayalos/launcher/HayTvPlayerPersonalization.kt').read_text()
        self.assertIn('val logos=listOf(70,85,100)',policy)
        self.assertIn('val logoScale get()=logo/100f',policy)
        self.assertIn('fun valid()=logo in logos',policy)
        self.assertIn('.takeIf{it.valid()}?:HayTvSourceCardStylePolicy.Style()',policy)
        self.assertIn('if(entry.kind=="live")ContentScale.Fit else ContentScale.Crop',s)
if __name__=='__main__':unittest.main()
