package com.lycus.assistant;

import android.app.Notification;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LycusNotificationListener extends NotificationListenerService {
    private static LycusNotificationListener instance;
    private static Context appContext;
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
    public static void setApplicationContext(Context context) { appContext = context == null ? null : context.getApplicationContext(); }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!pkg.equals(WA) && !pkg.equals(IG) && !pkg.equals(GMAIL)) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;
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
        List<TurkishCommandParser.Result> commands = TurkishCommandParser.parseSequence(raw);
        if (commands.size() > 1) {
            ArrayList<String> responses = new ArrayList<>();
            for (TurkishCommandParser.Result command : commands) responses.add(handleOne(command));
            return String.join(" Sonra: ", responses);
        }
        return handleOne(commands.get(0));
    }

    private static String handleOne(TurkishCommandParser.Result command) {
        switch (command.type) {
            case SEND_CONFIRM: return sendPendingReply();
            case CANCEL:
                pendingReply = null; pendingPackage = null;
                return "Cevap iptal edildi.";
            case NEXT_TRACK: return control("next");
            case PREVIOUS_TRACK: return control("previous");
            case SEEK_FORWARD: return control("seekForward");
            case SEEK_BACKWARD: return control("seekBackward");
            case RESTART_TRACK: return control("restart");
            case VOLUME_UP: return control("volumeUp");
            case VOLUME_DOWN: return control("volumeDown");
            case MUTE: return control("mute");
            case UNMUTE: return control("unmute");
            case PAUSE: return control("pause");
            case PLAY: return control("play");
            case READ_ALL: return readPending();
            case READ_EMAIL: return readPackage(GMAIL);
            case READ_INSTAGRAM: return readPackage(IG);
            case READ_WHATSAPP: return readPackage(WA);
            case REPLY:
                synchronized (latest) {
                    String pkg = "instagram".equals(command.appHint) ? IG : "whatsapp".equals(command.appHint) ? WA : latestConversationPackage;
                    if (pkg == null) return "Yanıtlanacak son WhatsApp veya Instagram bildirimi yok.";
                    StatusBarNotification notification = latest.get(pkg);
                    if (notification == null) return "Bu uygulamadan yanıtlanacak bir bildirim yok.";
                    pendingReply = command.replyText; pendingPackage = pkg;
                    CharSequence who = notification.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
                    return "Gönderilecek cevap " + (who == null ? "son gönderene" : who) + " kişisine: " + pendingReply + ".";
                }
            default:
                return "Komutu anlayamadım. Örnek: ‘mesajları oku’, ‘müziği duraklat’, ‘son mesaja cevap ver: tamam’ veya ‘maili oku’.";
        }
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
    private static String control(String action) {
        LycusNotificationListener service = instance;
        if (action.startsWith("volume") || action.equals("mute") || action.equals("unmute")) {
            Context context = service != null ? service : appContext;
            if (context == null) return "Ses kontrolü için uygulamayı açıp tekrar dene.";
            AudioManager audio = (AudioManager) context.getSystemService(AUDIO_SERVICE);
            if (action.equals("volumeUp")) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
            else if (action.equals("volumeDown")) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
            else if (action.equals("mute")) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
            else audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
            return action.equals("volumeUp") ? "Müzik sesi artırıldı." : action.equals("volumeDown") ? "Müzik sesi azaltıldı." : action.equals("mute") ? "Müzik sessize alındı." : "Müziğin sesi açıldı.";
        }
        if (service == null) return "Medya erişimi kapalı. Bildirim erişimini ayarlardan aç.";
        try {
            MediaSessionManager manager = (MediaSessionManager) service.getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> sessions = manager.getActiveSessions(new ComponentName(service, LycusNotificationListener.class));
            MediaController selected = null;
            for (MediaController media : sessions) {
                if (selected == null) selected = media;
                if (media.getPlaybackState() != null && media.getPlaybackState().getState() == android.media.session.PlaybackState.STATE_PLAYING) { selected = media; break; }
            }
            if (selected == null) return "Kontrol edilecek etkin bir müzik oturumu bulunamadı.";
            MediaController.TransportControls controls = selected.getTransportControls();
            if (action.equals("next")) controls.skipToNext();
            else if (action.equals("previous")) controls.skipToPrevious();
            else if (action.equals("pause")) controls.pause();
            else if (action.equals("seekForward") || action.equals("seekBackward") || action.equals("restart")) {
                android.media.session.PlaybackState playback = selected.getPlaybackState();
                if (playback == null || (playback.getActions() & android.media.session.PlaybackState.ACTION_SEEK_TO) == 0)
                    return "Bu müzik uygulaması parça içinde sarmayı desteklemiyor.";
                if (action.equals("restart")) controls.seekTo(0L);
                else {
                    long delta = action.equals("seekForward") ? 15000L : -15000L;
                    controls.seekTo(Math.max(0L, playback.getPosition() + delta));
                }
            } else controls.play();
            if (action.equals("next")) return "Sonraki parçaya geçildi.";
            if (action.equals("previous")) return "Önceki parçaya geçildi.";
            if (action.equals("pause")) return "Müzik duraklatıldı.";
            if (action.equals("seekForward")) return "Müzikte 15 saniye ileri sarıldı.";
            if (action.equals("seekBackward")) return "Müzikte 15 saniye geri sarıldı.";
            if (action.equals("restart")) return "Parçanın başına dönüldü.";
            return "Müzik devam ediyor.";
        } catch (SecurityException e) { return "Medya oturumu izni kapalı. Bildirim erişimini Lycus için aç."; }
    }
    private static String appName(String pkg) { return pkg.equals(WA) ? "WhatsApp" : pkg.equals(IG) ? "Instagram" : "Gmail"; }
}
