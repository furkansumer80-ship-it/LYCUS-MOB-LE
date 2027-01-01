package com.lycus.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Explicit, offline command vocabulary. No generative model is used. */
public final class TurkishCommandParser {
    public enum Type {
        SEND_CONFIRM, CANCEL, NEXT_TRACK, PREVIOUS_TRACK, SEEK_FORWARD, SEEK_BACKWARD, RESTART_TRACK,
        VOLUME_UP, VOLUME_DOWN, MUTE, UNMUTE,
        PAUSE, PLAY, READ_ALL, READ_EMAIL, READ_INSTAGRAM, READ_WHATSAPP, REPLY, UNKNOWN
    }

    public static final class Result {
        public final Type type;
        public final String replyText;
        public final String appHint;
        Result(Type type, String replyText, String appHint) {
            this.type = type; this.replyText = replyText; this.appHint = appHint;
        }
    }

    private TurkishCommandParser() { }

    public static Result parse(String raw) {
        if (raw == null) return result(Type.UNKNOWN);
        String c = normalize(raw);
        if (oneOf(c, "gonder", "evet gonder", "onayla gonder")) return result(Type.SEND_CONFIRM);
        if (oneOf(c, "iptal", "vazgec")) return result(Type.CANCEL);

        if (hasAny(c, "ileri sar", "muzigi ileri sar", "sarkiyi ileri sar", "15 saniye ileri")) return result(Type.SEEK_FORWARD);
        if (hasAny(c, "geri sar", "muzigi geri sar", "sarkiyi geri sar", "15 saniye geri")) return result(Type.SEEK_BACKWARD);
        if (hasAny(c, "basa sar", "sarkiyi basa al", "bastan cal", "tekrar basa al")) return result(Type.RESTART_TRACK);
        if (hasAny(c, "sonraki", "sonraki sarki", "atla", "ileri al", "bir sonraki", "muzigi degistir")) return result(Type.NEXT_TRACK);
        if (hasAny(c, "onceki", "bir onceki sarki", "onceki sarki", "geri git", "geri al", "muzigi geri al")) return result(Type.PREVIOUS_TRACK);
        if (hasAny(c, "sesi kis", "muzigin sesini kis", "sesi azalt", "volume down")) return result(Type.VOLUME_DOWN);
        if (hasAny(c, "sesi ac", "muzigin sesini ac", "sesi artir", "volume up")) return result(Type.VOLUME_UP);
        if (hasAny(c, "muzigi sessize al", "sesi kapat", "sessize al", "mute")) return result(Type.MUTE);
        if (hasAny(c, "sessizi kaldir", "sesi geri ac", "sessizden cikar", "unmute")) return result(Type.UNMUTE);
        if (hasAny(c, "duraklat", "muzigi durdur", "muzik durdur", "muzigi kapat", "pause")) return result(Type.PAUSE);
        if (hasAny(c, "devam et", "cal", "oynat", "muzigi ac", "play")) return result(Type.PLAY);

        if (hasAny(c, "instagram mesajlarini oku", "instagrami oku", "instagram dm lerini oku", "instagramdan gelenleri oku", "dm leri oku")) return result(Type.READ_INSTAGRAM);
        if (hasAny(c, "whatsapp mesajlarini oku", "whatsappi oku", "wp mesajlarini oku", "whatsapptan gelenleri oku")) return result(Type.READ_WHATSAPP);
        if (hasAny(c, "maili oku", "mailleri oku", "maillerimi oku", "gelen mailleri oku", "e postami oku", "e postalari oku", "epostalarimi oku", "gmaili oku", "gmailden gelenleri oku", "mail var mi", "mail geldi mi", "yeni mail geldi mi", "yeni e posta var mi", "e postalarimi kontrol et", "maillerimi kontrol et")) return result(Type.READ_EMAIL);
        if (hasAny(c, "mesajlari oku", "mesajlarimi oku", "bildirimleri oku", "yeni mesaj var mi", "mesaj geldi mi", "gelen mesajlari oku", "mesajlarima bak", "ne yazmis", "kim yazmis")) return result(Type.READ_ALL);

        String reply = extractReply(raw);
        if (reply != null && !reply.trim().isEmpty()) {
            String app = hasAny(c, "instagram") ? "instagram" : hasAny(c, "whatsapp") ? "whatsapp" : null;
            return new Result(Type.REPLY, reply.trim(), app);
        }
        return result(Type.UNKNOWN);
    }

    /** Splits explicitly chained actions while keeping all reply text intact. */
    public static List<Result> parseSequence(String raw) {
        ArrayList<Result> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty() || extractReply(raw) != null) { out.add(parse(raw)); return out; }
        String[] parts = raw.split("(?iu)\\s+(?:ondan sonra|ve sonra|sonra|ardından|ardindan)\\s+");
        for (String part : parts) if (!part.trim().isEmpty()) out.add(parse(part));
        if (out.isEmpty()) out.add(result(Type.UNKNOWN));
        return out;
    }

    private static String extractReply(String raw) {
        String lower = raw.toLowerCase(new Locale("tr", "TR"));
        String[] markers = {"cevap ver", "cevap yaz", "cevapla", "şunu gönder", "sunu gonder", "şunu yaz", "sunu yaz",
                "şöyle yaz", "soyle yaz", "diye yaz", "diye cevapla", "cevabı şu olsun", "cevabi su olsun"};
        for (String marker : markers) {
            int i = lower.indexOf(marker);
            if (i >= 0) {
                String tail = raw.substring(i + marker.length()).replaceFirst("^[\\s:,.!?]+", "").trim();
                if (tail.startsWith("diye ")) tail = tail.substring(5).trim();
                if (tail.startsWith("şunu ")) tail = tail.substring(5).trim();
                return tail;
            }
        }
        return null;
    }

    private static String normalize(String value) {
        String lower = value.toLowerCase(new Locale("tr", "TR")).replace('ı', 'i');
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
    }
    private static boolean hasAny(String text, String... phrases) {
        for (String phrase : phrases) {
            String p = normalize(phrase);
            if (text.equals(p) || text.startsWith(p + " ") || text.endsWith(" " + p) || text.contains(" " + p + " ")) return true;
        }
        return false;
    }
    private static boolean oneOf(String text, String... phrases) { for (String phrase : phrases) if (text.equals(normalize(phrase))) return true; return false; }
    private static Result result(Type type) { return new Result(type, null, null); }
}
