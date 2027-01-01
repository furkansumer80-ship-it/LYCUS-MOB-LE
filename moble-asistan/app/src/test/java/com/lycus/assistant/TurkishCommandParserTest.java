package com.lycus.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class TurkishCommandParserTest {
    @Test public void recognizesAccentedAndUnaccentedMusicCommands() {
        assertEquals(TurkishCommandParser.Type.PAUSE, TurkishCommandParser.parse("Müziği duraklat").type);
        assertEquals(TurkishCommandParser.Type.PLAY, TurkishCommandParser.parse("muzigi ac").type);
        assertEquals(TurkishCommandParser.Type.NEXT_TRACK, TurkishCommandParser.parse("Sonraki şarkıya geç").type);
        assertEquals(TurkishCommandParser.Type.PREVIOUS_TRACK, TurkishCommandParser.parse("önceki şarkı").type);
    }

    @Test public void separatesSeekingFromChangingTrack() {
        assertEquals(TurkishCommandParser.Type.SEEK_FORWARD, TurkishCommandParser.parse("Müziği ileri sar").type);
        assertEquals(TurkishCommandParser.Type.SEEK_BACKWARD, TurkishCommandParser.parse("15 saniye geri").type);
        assertEquals(TurkishCommandParser.Type.NEXT_TRACK, TurkishCommandParser.parse("Müziği ileri al").type);
        assertEquals(TurkishCommandParser.Type.RESTART_TRACK, TurkishCommandParser.parse("Şarkıyı başa al").type);
    }

    @Test public void recognizesSoundControls() {
        assertEquals(TurkishCommandParser.Type.VOLUME_UP, TurkishCommandParser.parse("Müziğin sesini aç").type);
        assertEquals(TurkishCommandParser.Type.VOLUME_DOWN, TurkishCommandParser.parse("sesi kıs").type);
        assertEquals(TurkishCommandParser.Type.MUTE, TurkishCommandParser.parse("sessize al").type);
        assertEquals(TurkishCommandParser.Type.UNMUTE, TurkishCommandParser.parse("sessizi kaldır").type);
    }

    @Test public void supportsAppSpecificAndGeneralReads() {
        assertEquals(TurkishCommandParser.Type.READ_WHATSAPP, TurkishCommandParser.parse("WhatsApp mesajlarını oku").type);
        assertEquals(TurkishCommandParser.Type.READ_INSTAGRAM, TurkishCommandParser.parse("Instagram DM'lerini oku").type);
        assertEquals(TurkishCommandParser.Type.READ_EMAIL, TurkishCommandParser.parse("Yeni e-posta var mı?").type);
        assertEquals(TurkishCommandParser.Type.READ_ALL, TurkishCommandParser.parse("Gelen mesajları oku").type);
    }

    @Test public void keepsReplyTextAndAppTarget() {
        TurkishCommandParser.Result result = TurkishCommandParser.parse("WhatsApp'ta cevap ver: Tamam, sonra konuşuruz!");
        assertEquals(TurkishCommandParser.Type.REPLY, result.type);
        assertEquals("whatsapp", result.appHint);
        assertEquals("Tamam, sonra konuşuruz!", result.replyText);
    }

    @Test public void splitsExplicitMultiCommandButNeverSplitsReplyBody() {
        List<TurkishCommandParser.Result> commands = TurkishCommandParser.parseSequence("Müziği duraklat, sonra maili oku");
        assertEquals(2, commands.size());
        assertEquals(TurkishCommandParser.Type.PAUSE, commands.get(0).type);
        assertEquals(TurkishCommandParser.Type.READ_EMAIL, commands.get(1).type);

        commands = TurkishCommandParser.parseSequence("cevap ver: Sonra konuşuruz");
        assertEquals(1, commands.size());
        assertEquals("Sonra konuşuruz", commands.get(0).replyText);
    }

    @Test public void onlyExplicitSendPhraseConfirmsAndUnknownStaysUnknown() {
        assertEquals(TurkishCommandParser.Type.SEND_CONFIRM, TurkishCommandParser.parse("evet, gönder!").type);
        assertEquals(TurkishCommandParser.Type.CANCEL, TurkishCommandParser.parse("vazgeç").type);
        TurkishCommandParser.Result result = TurkishCommandParser.parse("hava bugün nasıl");
        assertEquals(TurkishCommandParser.Type.UNKNOWN, result.type);
        assertNull(result.replyText);
        assertTrue(TurkishCommandParser.parse("maili oku").appHint == null);
    }
}
