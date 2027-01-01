package com.lycus.assistant;

import android.app.Notification;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Intent;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LycusNotificationListener extends NotificationListenerService {
    private static LycusNotificationListener instance;
    private static final String WA = "com.whatsapp";
    private static final String IG = "com.instagram.android";
    private static final String GMAIL = "com.google.android.gm";
    private static final Map<String, StatusBarNotification> latest = new LinkedHashMap<>();
    private static final List<StatusBarNotification> inbox = new ArrayList<>();
    private static String pendingReply = null;
    private static String pendingPackage = null;
    private static String latestConversationPackage = null;

    @Override public void onListenerConnected() {
        super.onListenerConnected();
        instance = this;
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active != null) for (StatusBarNotification notification : active) onNotificationPosted(notification);
        } catch (SecurityException ignored) { }
    }
    @Override public void onListenerDisconnected() { instance = null; super.onListenerDisconnected(); }
    public static boolean isConnected() { return instance != null; }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!pkg.equals(WA) && !pkg.equals(IG) && !pkg.equals(GMAIL)) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;
        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (text == null) text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text == null) return;
        synchronized (latest) {
            latest.put(pkg, sbn);
            if (pkg.equals(WA) || pkg.equals(IG)) latestConversationPackage = pkg;
            inbox.add(sbn);
            while (inbox.size() > 50) inbox.remove(0);
        }
    }

    public static String readPending() {
        synchronized (latest) {
            if (inbox.isEmpty()) return "Yeni WhatsApp, Instagram veya Gmail bildirimi yok.";
            StringBuilder out = new StringBuilder();
            for (StatusBarNotification s : inbox) {
                Notification n = s.getNotification();
                CharSequence who = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence body = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
                if (body == null) body = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                if (body == null) continue;
                String app = appName(s.getPackageName());
                out.append(app).append(", ").append(who == null ? "bildirim" : who).append(": ").append(body).append(". ");
            }
            inbox.clear();
            return out.length() == 0 ? "Okunabilir bildirim yok." : out.toString();
        }
    }

    public static String handleCommand(String raw) {
        String c = normalize(raw);
        if (c.equals("gonder") || c.equals("evet gonder") || c.equals("onayla gonder")) {
            return sendPendingReply();
        }
        if (c.equals("iptal") || c.equals("vazgec")) { pendingReply = null; pendingPackage = null; return "Cevap iptal edildi."; }
        if (containsAny(c, "sonraki", "ileri sar", "sonraki sarki", "atla", "ileri al")) return control("next", c);
        if (containsAny(c, "onceki", "önceki", "geri sar", "geri al", "bir onceki sarki")) return control("previous", c);
        if (containsAny(c, "duraklat", "muzigi durdur", "muzik durdur", "muzigi kapat", "pause")) return control("pause", c);
        if (containsAny(c, "devam et", "cal", "oynat", "muzigi ac", "play")) return control("play", c);
        if (containsAny(c, "mesajlari oku", "mesajlarimi oku", "bildirimleri oku", "yeni mesaj var mi", "ne yazmis")) return readPending();
        if (containsAny(c, "maili oku", "mailleri oku", "e postalari oku", "epostalarimi oku", "gmaili oku", "mail var mi")) return readPackage(GMAIL);
        if (containsAny(c, "instagram mesajlarini oku", "instagrami oku")) return readPackage(IG);
        if (containsAny(c, "whatsapp mesajlarini oku", "whatsappi oku")) return readPackage(WA);

        String body = extractReply(raw);
        if (body != null && !body.trim().isEmpty()) {
            String pkg = c.contains("instagram") ? IG : (c.contains("whatsapp") ? WA : latestReplyPackage());
            if (pkg == null) return "Yanıtlanacak son WhatsApp veya Instagram bildirimi yok.";
            if (!latest.containsKey(pkg)) return "Bu uygulamadan yanıtlanacak bir bildirim yok.";
            pendingReply = body.trim(); pendingPackage = pkg;
            CharSequence who = latest.get(pkg).getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
            return "Gönderilecek cevap " + (who == null ? "son gönderene" : who) + " kişisine: " + pendingReply + ".";
        }
        return "Komutu anlayamadım. Örnek: ‘mesajları oku’, ‘müziği duraklat’, ‘son mesaja cevap ver: tamam’ veya ‘maili oku’.";
    }

    private static String extractReply(String raw) {
        String[] markers = {"cevap ver", "cevapla", "şunu gönder", "sunu gonder", "diye yaz", "şöyle yaz", "soyle yaz"};
        String lower = raw.toLowerCase(new Locale("tr", "TR"));
        for (String marker : markers) {
            int i = lower.indexOf(marker);
            if (i >= 0) {
                String result = raw.substring(i + marker.length()).replaceFirst("^[\\s:,.]+", "").trim();
                if (result.startsWith("diye ")) result = result.substring(5).trim();
                return result;
            }
        }
        return null;
    }
    private static String latestReplyPackage() {
        return latestConversationPackage;
    }
    private static String sendPendingReply() {
        if (pendingReply == null || pendingPackage == null) return "Onaylanacak bekleyen bir cevap yok.";
        StatusBarNotification sbn = latest.get(pendingPackage);
        if (sbn == null) return "Bildirim artık mevcut değil; cevabı yeniden hazırla.";
        Notification.Action chosen = null;
        if (sbn.getNotification().actions != null) for (Notification.Action a : sbn.getNotification().actions) {
            if (a == null || a.getRemoteInputs() == null || a.actionIntent == null) continue;
            for (RemoteInput input : a.getRemoteInputs()) {
                if (input.getAllowFreeFormInput()) { chosen = a; break; }
            }
            if (chosen != null) break;
        }
        if (chosen == null) return "Bu bildirimin hızlı yanıt eylemi yok. Mesajı göndermek için uygulama içinden yanıtlaman gerekiyor.";
        try {
            Intent fillIn = new Intent();
            Bundle values = new Bundle();
            for (RemoteInput input : chosen.getRemoteInputs()) if (input.getAllowFreeFormInput()) values.putCharSequence(input.getResultKey(), pendingReply);
            RemoteInput.addResultsToIntent(chosen.getRemoteInputs(), fillIn, values);
            chosen.actionIntent.send(LycusNotificationListener.instance, 0, fillIn);
            pendingReply = null; pendingPackage = null;
            return "Cevap gönderildi.";
        } catch (Exception e) { return "Cevap gönderilemedi. Bildirim süresi dolmuş olabilir."; }
    }
    private static String readPackage(String pkg) {
        synchronized (latest) {
            StringBuilder out = new StringBuilder();
            for (StatusBarNotification s : inbox) if (s.getPackageName().equals(pkg)) {
                Notification n = s.getNotification();
                CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
                if (text == null) text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                if (text != null) out.append(title == null ? "Bildirim" : title).append(": ").append(text).append(". ");
            }
            return out.length() == 0 ? "" : out.toString();
        }
    }
    private static String control(String action, String c) {
        LycusNotificationListener service = instance;
        if (service == null) return "Medya erişimi kapalı. Bildirim erişimini ayarlardan aç.";
        try {
            MediaSessionManager manager = (MediaSessionManager) service.getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> sessions = manager.getActiveSessions(new ComponentName(service, LycusNotificationListener.class));
            for (MediaController m : sessions) {
                MediaController.TransportControls t = m.getTransportControls();
                if (action.equals("next")) t.skipToNext();
                else if (action.equals("previous")) t.skipToPrevious();
                else if (action.equals("pause")) t.pause();
                else t.play();
                return action.equals("next") ? "Sonraki parçaya geçildi." : action.equals("previous") ? "Önceki parçaya geçildi." : action.equals("pause") ? "Müzik duraklatıldı." : "Müzik devam ediyor.";
            }
            return "Kontrol edilecek etkin bir müzik oturumu bulunamadı.";
        } catch (SecurityException e) { return "Medya oturumu izni kapalı. Bildirim erişimini Lycus için aç."; }
    }
    private static String normalize(String s) {
        String x = s.toLowerCase(new Locale("tr", "TR")).replace('ı', 'i');
        return Normalizer.normalize(x, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }
    private static boolean containsAny(String s, String... words) { for (String w : words) if (s.contains(normalize(w))) return true; return false; }
    private static String appName(String pkg) { return pkg.equals(WA) ? "WhatsApp" : pkg.equals(IG) ? "Instagram" : "Gmail"; }
}
