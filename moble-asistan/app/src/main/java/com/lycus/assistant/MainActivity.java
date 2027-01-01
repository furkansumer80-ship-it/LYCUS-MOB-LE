package com.lycus.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int MIC_REQUEST = 10;
    private TextView resultText;
    private Button talkButton;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean sessionMode = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LycusNotificationListener.setApplicationContext(getApplicationContext());
        getWindow().setStatusBarColor(0xff101d38);
        getWindow().setNavigationBarColor(0xfff4f6fb);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                ttsReady = true;
                tts.setLanguage(new Locale("tr", "TR"));
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { }
                    @Override public void onDone(String id) { continueSession(); }
                    @Override public void onError(String id) { continueSession(); }
                });
            }
        });
        buildUi();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(30));
        page.setBackgroundColor(0xfff4f6fb);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(22), dp(20), dp(22));
        header.setBackground(shape(0xff142344, 24));
        header.addView(text("MOBLE ASİSTAN", 13, 0xffa8c4ff, true));
        header.addView(gap(8));
        header.addView(text("Telefonun,\nsenin sesinle.", 28, 0xffffffff, true));
        header.addView(gap(8));
        header.addView(text("Mesajları dinle, müziği yönet. Komutlar uygulamanın içinde eşleştirilir.", 15, 0xffd6e1f5, false));
        page.addView(header, fullWidth());

        page.addView(gap(18));
        page.addView(text("Kurulum", 21, 0xff17243e, true));
        page.addView(gap(10));
        LinearLayout permissions = card();
        addPermissionRow(permissions, "Mikrofon", "Sesli komutunu duymak için kullanılır.", true);
        permissions.addView(divider());
        addPermissionRow(permissions, "Bildirim ve medya erişimi", "Mesaj bildirimlerini okumak ve etkin müzik uygulamasını kontrol etmek için gerekir.", false);
        page.addView(permissions, fullWidth());

        page.addView(gap(18));
        page.addView(text("Hazır olduğunda", 21, 0xff17243e, true));
        page.addView(gap(10));
        talkButton = button("🎙   Konuşma oturumunu başlat", 0xff315fd2, 0xffffffff);
        talkButton.setOnClickListener(v -> onTalkPressed());
        page.addView(talkButton, fullWidth());
        page.addView(gap(8));
        Button read = button("Mesaj ve e-posta bildirimlerini oku", 0xffffffff, 0xff1c2b4b);
        read.setOnClickListener(v -> say(LycusNotificationListener.readPending()));
        page.addView(read, fullWidth());

        page.addView(gap(12));
        resultText = text("Sonuçlar ve asistanın yanıtı burada görünür.", 15, 0xff263653, false);
        LinearLayout output = card();
        output.addView(text("ASİSTAN", 11, 0xff526a93, true)); output.addView(gap(6)); output.addView(resultText);
        page.addView(output, fullWidth());

        page.addView(gap(18));
        page.addView(text("Komut örnekleri", 21, 0xff17243e, true));
        page.addView(gap(8));
        LinearLayout examples = card();
        examples.addView(text("“WhatsApp mesajlarını oku”\n“Son mesaja cevap ver: Tamam, geliyorum”\n“Gönder” veya “İptal”\n“Müziği duraklat / devam et / sonraki / önceki”\n“15 saniye ileri sar / geri sar”\n“Sesi artır / kıs / sessize al”\n“Müziği duraklat, sonra maili oku”", 15, 0xff263653, false));
        page.addView(examples, fullWidth());

        page.addView(gap(18));
        LinearLayout privacy = new LinearLayout(this);
        privacy.setOrientation(LinearLayout.VERTICAL); privacy.setPadding(dp(16), dp(15), dp(16), dp(15));
        privacy.setBackground(shape(0xffeaf0fb, 18));
        privacy.addView(text("İzinler ve indirme güvenliği", 16, 0xff17243e, true));
        privacy.addView(gap(5));
        privacy.addView(text("Moble Asistan internet izni istemez. Mikrofon, sen başlatınca uygulama ekrandayken dinler; düğmeyle veya “dinlemeyi durdur” diyerek kapatabilirsin. Bildirim erişimi Android’in kendi ayar ekranında verilir.", 13, 0xff425575, false));
        Button privacyButton = button("Veri ve gizlilik ayrıntıları", 0xffdce7fb, 0xff204a99);
        LinearLayout.LayoutParams privacyButtonParams = new LinearLayout.LayoutParams(-1, dp(46));
        privacyButtonParams.topMargin = dp(10);
        privacy.addView(privacyButton, privacyButtonParams);
        privacyButton.setOnClickListener(v -> showPrivacyDetails());
        page.addView(privacy, fullWidth());
        scroll.addView(page);
        setContentView(scroll);
        refreshPermissions();
    }

    private void addPermissionRow(LinearLayout parent, String heading, String detail, boolean microphone) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL); row.setPadding(dp(15), dp(14), dp(15), dp(13));
        LinearLayout top = new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(heading, 16, 0xff17243e, true));
        TextView details = text(detail, 13, 0xff596b87, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2); dlp.topMargin = dp(4); words.addView(details, dlp);
        top.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = text("", 12, 0xff24724b, true);
        badge.setTag(microphone ? "mic-badge" : "access-badge"); top.addView(badge);
        row.addView(top);
        Button action = button(microphone ? "Mikrofon iznini ver" : "Android ayarlarını aç", 0xffedf2fc, 0xff204a99);
        action.setTag(microphone ? "mic-action" : "access-action");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, dp(48)); alp.topMargin = dp(10); row.addView(action, alp);
        if (microphone) action.setOnClickListener(v -> onTalkPressed());
        else action.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        parent.addView(row);
    }

    @Override protected void onResume() { super.onResume(); refreshPermissions(); }
    private void refreshPermissions() {
        if (resultText != null && !LycusNotificationListener.isConnected()) resultText.setText("Bildirim ve medya erişimini Kurulum bölümünden aç.");
        View root = findViewById(android.R.id.content);
        if (root instanceof ViewGroup) updateBadges((ViewGroup) root);
    }
    private void updateBadges(ViewGroup group) {
        for (int i=0; i<group.getChildCount(); i++) {
            View v = group.getChildAt(i);
            if (v instanceof TextView && v.getTag() != null) {
                String tag = v.getTag().toString();
                boolean ok = tag.startsWith("mic-") ? hasMicPermission() : LycusNotificationListener.isConnected();
                if (tag.endsWith("badge")) {
                    ((TextView)v).setText(ok ? "● Etkin" : "● Gerekli");
                    ((TextView)v).setTextColor(ok ? 0xff24724b : 0xffa45a1d);
                } else if (tag.equals("mic-action")) {
                    ((TextView)v).setText(ok ? "Konuşma oturumunu başlat" : "Mikrofon iznini ver");
                }
            } else if (v instanceof ViewGroup) updateBadges((ViewGroup)v);
        }
    }
    private boolean hasMicPermission() { return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }

    private void onTalkPressed() {
        if (sessionMode) { stopConversation(); return; }
        if (!hasMicPermission()) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST); return; }
        sessionMode = true;
        talkButton.setText("■   Dinlemeyi durdur");
        say("Dinleme açık. Komutunu söyle.");
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshPermissions();
        if (requestCode == MIC_REQUEST && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            sessionMode = true;
            talkButton.setText("■   Dinlemeyi durdur");
            say("Dinleme açık. Komutunu söyle.");
        }
        else if (requestCode == MIC_REQUEST && resultText != null) resultText.setText("Sesli komut için mikrofon izni gerekli.");
    }
    private void listen() {
        if (!sessionMode) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopConversation(); say("Bu cihazda Android ses tanıma hizmeti bulunamadı."); return; }
        if (recognizer != null) recognizer.destroy();
        if (talkButton != null) talkButton.setText("■   Dinlemeyi durdur · dinliyorum");
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { if (resultText != null) resultText.setText("Seni dinliyorum…"); }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float r) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() { if (resultText != null) resultText.setText("Komut işleniyor…"); }
            public void onError(int e) {
                if (sessionMode && e != SpeechRecognizer.ERROR_CLIENT) {
                    if (resultText != null) resultText.setText("Seni duyamadım; yeniden dinliyorum…");
                    handler.postDelayed(() -> { if (sessionMode) listen(); }, 700);
                } else if (talkButton != null) talkButton.setText("🎙   Konuşma oturumunu başlat");
            }
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle p) {}
            public void onResults(Bundle results) {
                if (!sessionMode) return;
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) { continueSession(); return; }
                String spoken = matches.get(0);
                if (spoken.toLowerCase(new Locale("tr", "TR")).contains("dinlemeyi durdur")
                        || spoken.toLowerCase(new Locale("tr", "TR")).contains("konuşmayı bitir")) {
                    stopConversation(); say("Dinleme kapatıldı."); return;
                }
                String response = LycusNotificationListener.handleCommand(spoken);
                if (response.startsWith("Gönderilecek cevap")) response += " Onaylamak için tekrar konuşup ‘gönder’ de.";
                say(response);
            }
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        recognizer.startListening(intent);
    }

    private void say(String value) {
        String text = value == null || value.trim().isEmpty() ? "Okunacak yeni bildirim yok." : value;
        if (resultText != null) resultText.setText(text);
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "moble-asistan-readout");
        else if (sessionMode) handler.postDelayed(() -> { if (sessionMode) listen(); }, 1500);
    }
    private void continueSession() { runOnUiThread(() -> { if (sessionMode) handler.postDelayed(() -> { if (sessionMode) listen(); }, 450); }); }
    private void stopConversation() {
        sessionMode = false;
        handler.removeCallbacksAndMessages(null);
        if (tts != null) tts.stop();
        if (recognizer != null) { recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        if (talkButton != null) talkButton.setText("🎙   Konuşma oturumunu başlat");
    }
    @Override protected void onStop() {
        if (sessionMode) stopConversation();
        super.onStop();
    }
    private void showPrivacyDetails() {
        new AlertDialog.Builder(this)
                .setTitle("Moble Asistan · Gizlilik")
                .setMessage("• Uygulama INTERNET izni istemez ve kendi sunucusuna veri göndermez.\n\n• Bildirim erişimi WhatsApp, Instagram ve Gmail bildirimlerinin başlık/önizleme metnini okuyabilmek ve medya oturumunu görebilmek için gerekir. İçerik uygulama belleğinde geçici tutulur.\n\n• Mikrofon oturumunu sen başlatırsın. Uygulama ekrandayken dinler; “dinlemeyi durdur” diyerek veya uygulamadan çıkarak kapatabilirsin. Android’in seçili konuşma tanıma sağlayıcısı sesi işleyebilir; çevrimdışı tercih edilir ama sağlayıcının bunu desteklemesi gerekir.\n\n• Cevap, önce hazırlanır; gönderim için ayrıca “Gönder” demen gerekir. Yalnızca bildirimin hızlı yanıt eylemi destekleniyorsa yollanabilir.\n\n• Bu APK GitHub’dan doğrudan indirildiği için Play Protect geliştiriciyi doğrulanmış bulmayabilir. Bu bir güvenlik onayı değildir. Uyarıyı uygulama içinden kapatmak mümkün değildir; Google Play’de yayınlamak için Play Console incelemesi ve uygulama imzalama gerekir.")
                .setPositiveButton("Anladım", null)
                .show();
    }
    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(15), dp(14), dp(15), dp(14)); l.setBackground(shape(0xffffffff, 18)); return l;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setLineSpacing(dp(2), 1f); return v;
    }
    private Button button(String label, int bg, int fg) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(15); b.setTextColor(fg);
        b.setBackground(shape(bg, 16)); b.setMinHeight(dp(50)); b.setPadding(dp(12), dp(8), dp(12), dp(8));
        return b;
    }
    private View divider() { View v = new View(this); v.setBackgroundColor(0xffe7ebf2); v.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1))); return v; }
    private View gap(int height) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(height))); return v; }
    private GradientDrawable shape(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private LinearLayout.LayoutParams fullWidth() { return new LinearLayout.LayoutParams(-1, -2); }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
