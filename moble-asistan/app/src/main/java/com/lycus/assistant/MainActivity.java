package com.lycus.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView status, transcript;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff172554);
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                ttsReady = true;
                tts.setLanguage(new Locale("tr", "TR"));
            }
        });
        buildUi();
        requestMicPermission();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 36, 24, 24);
        root.setBackgroundColor(0xfff8fafc);
        TextView title = new TextView(this);
        title.setText("MOBLE ASİSTAN"); title.setTextSize(30); title.setTextColor(0xff172554);
        TextView subtitle = new TextView(this);
        subtitle.setText("Sesli telefon yardımcın · Komutlar cihazda eşleştirilir");
        subtitle.setTextSize(15); subtitle.setTextColor(0xff475569);
        status = new TextView(this); status.setTextSize(15); status.setTextColor(0xff334155);
        status.setText("Kurulum gerekiyor: bildirim erişimini aç.");
        transcript = new TextView(this); transcript.setTextSize(16); transcript.setTextColor(0xff0f172a);
        transcript.setText("Hazır komut örnekleri:\n• Mesajları oku\n• Müziği duraklat / devam et / sonraki / önceki\n• Son mesaja cevap ver: [cevabın]\n• E-postaları oku");
        Button access = button("Bildirim ve medya erişimini aç");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        Button mic = button("🎙  Moble Asistan’a konuş");
        mic.setOnClickListener(v -> listen());
        Button read = button("Bekleyen mesajları oku");
        read.setOnClickListener(v -> say(LycusNotificationListener.readPending()));
        root.addView(title); root.addView(subtitle); root.addView(gap(20)); root.addView(status);
        root.addView(gap(12)); root.addView(access); root.addView(mic); root.addView(read);
        ScrollView scroll = new ScrollView(this); scroll.addView(transcript);
        root.addView(gap(18)); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        updateAccessStatus();
    }

    private Button button(String text) {
        Button b = new Button(this); b.setText(text); b.setAllCaps(false);
        return b;
    }
    private View gap(int h) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, h)); return v; }
    private void requestMicPermission() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 11);
    }
    @Override protected void onResume() { super.onResume(); updateAccessStatus(); }
    private void updateAccessStatus() {
        if (status != null) status.setText(LycusNotificationListener.isConnected()
                ? "Erişim açık. Bildirimler geldikçe okunabilir ve yanıtlanabilir."
                : "Bildirim erişimi kapalı. Kurulum düğmesinden Moble Asistan’ı etkinleştir.");
    }
    private void listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { status.setText("Bu cihazda Android ses tanıma hizmeti bulunamadı."); return; }
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { status.setText("Dinliyorum…"); }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float r) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() { status.setText("Komut işleniyor…"); }
            public void onError(int e) { status.setText("Ses tanınmadı. Mikrofona basıp yeniden deneyebilirsin."); }
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle p) {}
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) return;
                String command = matches.get(0);
                transcript.setText("Sen: " + command);
                String response = LycusNotificationListener.handleCommand(command);
                status.setText(response);
                if (response.startsWith("Gönderilecek cevap")) {
                    say(response + " Onaylamak için ‘gönder’, iptal için ‘iptal’ de.");
                } else say(response);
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
    private void say(String text) {
        if (text == null || text.trim().isEmpty()) text = "Okunacak yeni bildirim yok.";
        status.setText(text);
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lycus-readout");
    }
    @Override protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
