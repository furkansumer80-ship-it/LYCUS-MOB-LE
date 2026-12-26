package com.example

import com.example.ai.TurkishNumberWords
import org.junit.Assert.assertEquals
import org.junit.Test

class TurkishNumberWordsTest {

    @Test
    fun normalizesBasicAndCompoundNumbers() {
        assertEquals("sesi yuzde 40 yap", TurkishNumberWords.normalizeSpokenNumbers("sesi yuzde kirk yap"))
        assertEquals("30 saniye ilerlet", TurkishNumberWords.normalizeSpokenNumbers("otuz saniye ilerlet"))
        assertEquals("10 dakikalik sayac baslat", TurkishNumberWords.normalizeSpokenNumbers("on dakikalik sayac baslat"))
        assertEquals("sesi 35 yap", TurkishNumberWords.normalizeSpokenNumbers("sesi otuz bes yap"))
        assertEquals("parlaklik 100", TurkishNumberWords.normalizeSpokenNumbers("parlaklik yuz"))
        assertEquals("saat 7 de", TurkishNumberWords.normalizeSpokenNumbers("saat yedide"))
    }

    @Test
    fun preservesIdiomaticTurkishPhrases() {
        assertEquals("biraz kis", TurkishNumberWords.normalizeSpokenNumbers("biraz kis"))
        assertEquals("bir tik ac", TurkishNumberWords.normalizeSpokenNumbers("bir tik ac"))
        assertEquals("bir sonrakine gec", TurkishNumberWords.normalizeSpokenNumbers("bir sonrakine gec"))
    }
}
