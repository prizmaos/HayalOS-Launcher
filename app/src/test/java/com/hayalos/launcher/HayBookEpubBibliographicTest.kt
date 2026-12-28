package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookEpubBibliographicTest{
 @Test fun selectsMetadataOnlyAndReadsExplicitCalibreSeries(){
    val raw="""<package xmlns:dc="http://purl.org/dc/elements/1.1/"><metadata>
        <dc:identifier>urn:isbn:978-0-306-40615-7</dc:identifier><dc:publisher>Işık</dc:publisher>
        <dc:date>1987-04-12</dc:date>
        <dc:description>Yerel açıklama</dc:description><meta name="calibre:series" content="Klasikler"/>
        <meta name="calibre:series_index" content="2"/></metadata><manifest><dc:publisher>Yanlış</dc:publisher></manifest></package>"""
    assertEquals(HayBookBibliographic("9780306406157","Işık","Klasikler","2","Yerel açıklama","1987"),HayBookEpubBibliographic.parse(raw))
 }
 @Test fun explicitEpub3SeriesAndAmbiguousISBN(){
    val raw="""<package><metadata><dc:identifier>9780306406157</dc:identifier><dc:identifier>0306406152</dc:identifier>
        <dc:date>1999</dc:date><dc:date>2001</dc:date>
        <meta property="belongs-to-collection" id="s">Seri</meta><meta refines="#s" property="collection-type">series</meta>
        <meta refines="#s" property="group-position">3</meta></metadata></package>"""
    val m=HayBookEpubBibliographic.parse(raw)
    assertEquals("",m.isbn);assertEquals("",m.year);assertEquals("Seri",m.series);assertEquals("3",m.volume)
 }
 @Test fun existingManualValuesNeverOverwrittenOrSeriesVolumeMixed(){
    val current=HayBookBibliographic(publisher="Benim",series="Başka seri",year="1990")
    val candidate=HayBookBibliographic("9780306406157","EPUB","Seri","2","Açıklama","2022")
    val result=HayBookEpubBibliographic.fillEmpty(current,candidate)
    assertEquals("Benim",result.publisher)
    assertEquals("Başka seri",result.series)
    assertEquals("",result.volume)
    assertEquals("Açıklama",result.description)
    assertEquals("1990",result.year)
    assertEquals("2022",HayBookEpubBibliographic.fillEmpty(HayBookBibliographic(),candidate).year)
 }
}
